package lagoon;

import android.content.SharedPreferences;
import java.util.ArrayList;

final class LocalEmoji {
    private LocalEmoji() {}

    public static boolean active(int account) {
        return Zoom.localPremium && !UserConfig.getInstance(account).isPremium();
    }

    private static SharedPreferences prefs(int account) {
        return ApplicationLoader.applicationContext.getSharedPreferences(
                "local_emoji_" + UserConfig.getInstance(account).getClientUserId(), 0);
    }

    public static TLRPC.EmojiStatus status(int account, TLRPC.User user) {
        if (user == null) return null;
        if (!user.self || !active(account) || user.id != UserConfig.getInstance(account).getClientUserId()) return user.emoji_status;
        SharedPreferences p = prefs(account);
        long id = p.getLong("status", 0);
        int until = p.getInt("until", 0);
        if (id == 0 || until > 0 && until <= System.currentTimeMillis()/1000) return user.emoji_status;
        TLRPC.TL_emojiStatus s = new TLRPC.TL_emojiStatus();
        s.document_id = id;
        if (until > 0) { s.flags = 1; s.until = until; }
        return s;
    }

    public static void setStatus(int account, Long id, Integer until) {
        SharedPreferences p = prefs(account);
        p.edit().putLong("status", id == null ? 0 : id).putInt("until", until == null ? 0 : until).apply();
        refresh(account);
        if (until != null && until > 0) {
            AndroidUtilities.runOnUIThread(() -> {
                if (active(account) && prefs(account).getInt("until", 0) == until) refresh(account);
            }, Math.max(1L, until * 1000L - System.currentTimeMillis() + 50));
        }
    }

    private static void refresh(int account) {
        TLRPC.User self = UserConfig.getInstance(account).getCurrentUser();
        if (self != null) NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.userEmojiStatusUpdated, self);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS);
    }

    public static boolean localText(int account, long dialog, int schedule) {
        return schedule == 0 && active(account) && dialog != UserConfig.getInstance(account).getClientUserId()
                && !DialogObject.isEncryptedDialog(dialog);
    }

    // Only the Unicode fallback goes on the wire. Keep offsets, never message bodies.
    public static String extract(int account, String text, ArrayList<TLRPC.MessageEntity> entities) {
        if (entities == null) return null;
        StringBuilder data = null;
        for (int i = entities.size()-1; i >= 0; i--) {
            if (!(entities.get(i) instanceof TLRPC.TL_messageEntityCustomEmoji)) continue;
            TLRPC.TL_messageEntityCustomEmoji e = (TLRPC.TL_messageEntityCustomEmoji)entities.get(i);
            TLRPC.Document doc = e.document != null ? e.document : AnimatedEmojiDrawable.findDocument(account, e.document_id);
            if (doc != null && MessageObject.isFreeEmoji(doc)) continue;
            entities.remove(i);
            if (data == null) data = new StringBuilder().append(text.hashCode());
            data.append(',').append(e.offset).append(',').append(e.length).append(',').append(e.document_id);
        }
        return data == null ? null : data.toString();
    }

    private static String key(long dialog, int id) { return "m"+dialog+"_"+id; }

    public static void remember(int account, long dialog, int id, String data) {
        if (data == null) return;
        SharedPreferences p = prefs(account);
        String k = key(dialog,id);
        int slot = p.getInt("next",0);
        String old = p.getString("slot"+slot,null);
        SharedPreferences.Editor edit = p.edit();
        if (old != null) edit.remove(old);
        edit.putString("slot"+slot,k).putInt("next",(slot+1)%512).putString(k,data).apply();
    }

    public static void confirm(int account, long dialog, int oldId, int id) {
        if (!Zoom.localPremium || oldId == id) return;
        SharedPreferences p = prefs(account);
        String old = key(dialog,oldId);
        String data = p.getString(old,null);
        if (data == null) return;
        remember(account,dialog,id,data);
        p.edit().remove(old).apply();
    }

    public static ArrayList<TLRPC.MessageEntity> display(int account, long dialog, int id, CharSequence text, ArrayList<TLRPC.MessageEntity> source) {
        if (text == null || !active(account)) return source;
        String data = prefs(account).getString(key(dialog,id),null);
        if (data == null) return source;
        String[] parts = data.split(",");
        if (!parts[0].equals(Integer.toString(text.toString().hashCode()))) return source;
        ArrayList<TLRPC.MessageEntity> result = source == null ? new ArrayList<>() : new ArrayList<>(source);
        try {
            for (int i=1;i+2<parts.length;i+=3) {
                TLRPC.TL_messageEntityCustomEmoji e = new TLRPC.TL_messageEntityCustomEmoji();
                e.offset = Integer.parseInt(parts[i]);
                e.length = Integer.parseInt(parts[i+1]);
                e.document_id = Long.parseLong(parts[i+2]);
                if (e.offset >= 0 && e.length > 0 && e.offset <= text.length()-e.length) result.add(e);
            }
        } catch (NumberFormatException ignored) { return source; }
        return result;
    }
}
class Zoom {static boolean localPremium=true;}
class ApplicationLoader {static android.content.Context applicationContext=org.robolectric.RuntimeEnvironment.getApplication();}
class TLRPC {
 static class User {boolean self=true; long id=1; EmojiStatus emoji_status;}
 static class EmojiStatus {}
 static class TL_emojiStatus extends EmojiStatus {int flags,until;long document_id;}
 static class Document {}
 static class MessageEntity {int offset,length;}
 static class TL_messageEntityCustomEmoji extends MessageEntity {long document_id; Document document;}
}
class UserConfig {
 static boolean premium;
 static UserConfig getInstance(int a){return new UserConfig();}
 long getClientUserId(){return 1;}
 boolean isPremium(){return premium;}
 TLRPC.User getCurrentUser(){return new TLRPC.User();}
}
class DialogObject {static boolean isEncryptedDialog(long id){return false;}}
class MessagesController {static int UPDATE_MASK_EMOJI_STATUS;}
class AndroidUtilities {static void runOnUIThread(Runnable r,long t){}}
class NotificationCenter {
 static int userEmojiStatusUpdated,updateInterfaces;
 static NotificationCenter getInstance(int a){return new NotificationCenter();}
 void postNotificationName(int i,Object obj){}
}
class AnimatedEmojiDrawable {static TLRPC.Document findDocument(int a,long id){return null;}}
class MessageObject {static boolean isFreeEmoji(TLRPC.Document d){return true;}}
