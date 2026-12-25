package lagoon;

import org.telegram.ui.ActionBar.EmojiThemes;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.theme.ThemeKey;
import org.telegram.ui.Components.ChatThemeBottomSheet.ChatThemeItem;
import org.telegram.messenger.MediaDataController;
import org.telegram.tgnet.TLRPC;
import java.util.ArrayList;

public final class Collection {
    static void startTheme(android.app.Activity activity){
        if(Zoom.prefs(activity).getBoolean("initial_heart",false))tryHeart(activity,0);
    }

    private static void tryHeart(android.app.Activity activity,int attempt){
        if(activity.isDestroyed()||activity.isFinishing())return;
        android.content.SharedPreferences prefs=Zoom.prefs(activity);
        if(!prefs.getBoolean("initial_heart",false))return;
        try{
            int account=Clo.account();
            MediaDataController controller = MediaDataController.getInstance(account);
            for (ChatThemeItem row : controller.defaultEmojiThemes) {
                EmojiThemes emoji = row.chatTheme;
                if (emoji == null || !("💜".equals(emoji.getEmoticonOrSlug()) || "💜".equals(emoji.emoji))) continue;
                if (applyHeart(emoji, account)) {
                    prefs.edit().remove("initial_heart").apply();
                    return;
                }
            }
            if (attempt == 0) controller.loadEmojiThemes();
        }catch(Exception|LinkageError e){
            if(attempt==5)android.util.Log.w("cclient","Purple heart theme unavailable",e);
        }
        if(attempt<5)activity.getWindow().getDecorView().postDelayed(()->tryHeart(activity,attempt+1),500L<<attempt);
    }


    private static boolean applyHeart(EmojiThemes emoji, int account) {
        TLRPC.TL_theme palette = emoji.getTlTheme(0);
        if (palette == null) return false;
        int index = -1;
        for (int i = 0; i < palette.settings.size(); i++) {
            String key = Theme.getBaseThemeKey(palette.settings.get(i));
            if ("Dark Blue".equals(key)) {
                index = i;
                break;
            }
            if ("Night".equals(key)) index = i;
        }
        if (index < 0) return false;
        Theme.ThemeInfo target = emoji.getThemeInfo(index);
        int accent = emoji.getAccentId(index);
        if (target == null) {
            TLRPC.TL_theme remote = emoji.getTlTheme(index);
            int slot = emoji.getSettingsIndex(index);
            if (remote == null || slot < 0 || slot >= remote.settings.size()) return false;
            target = Theme.getTheme(Theme.getBaseThemeKey(remote.settings.get(slot)));
            if (target == null) return false;
            Theme.ThemeAccent found = target.accentsByThemeId == null ? null : target.accentsByThemeId.get(remote.id);
            if (found == null) found = target.createNewAccent(remote, account);
            if (found == null) return false;
            accent = found.id;
            target.setCurrentAccentId(accent);
        }
        Theme.switchThemeWithReveal(target, false, accent, null);
        return true;
    }

    private static final String[] icons="🌊 🍑 💎 🍵 🪸 🖋️ 🏜️ 🌿 🌌 🪐 🌆 🌑 🌃 🐬 🍇 📡 🍋 🪻 🐚 🍒 🔥 🦚".split(" ");
    private static final Theme.ThemeInfo[] presets = new Theme.ThemeInfo[icons.length];
    private static final int[] backgrounds = new int[icons.length], outgoing = new int[icons.length];

    private static boolean dark(int i) {
        return (i >= 8 && i < 16) || i >= 19;
    }
    private static int incoming(int i) {
        return dark(i) ? 0xff303948 : 0xffffffff;
    }

    public static void append(ArrayList<ChatThemeItem> rows, int account) {
        if (History.context != null && Zoom.prefs(History.context).getBoolean("initial_heart", false))
            Zoom.prefs(History.context).edit().remove("initial_heart").apply();
        if (rows.isEmpty()) return;
        ArrayList<ChatThemeItem> cards = new ArrayList<>(icons.length);
        for (int i = 0; i < presets.length; i++) {
            Theme.ThemeInfo info = presets[i];
            if (info == null) continue;
            EmojiThemes preview = EmojiThemes.createHomePreviewTheme(account);
            preview.emoji = icons[i];
            preview.key = ThemeKey.ofEmoticon(icons[i]);
            preview.chatTheme = TLRPC.ChatTheme.ofEmoticon(icons[i]);
            for (EmojiThemes.ThemeItem item : preview.items) {
                item.themeInfo = info;
                item.accentId = info.currentAccentId;
                item.inBubbleColor = incoming(i);
                item.outBubbleColor = item.outLineColor = outgoing[i];
                item.patternBgColor = backgrounds[i];
            }
            ChatThemeItem card = new ChatThemeItem(preview);
            card.themeIndex = dark(i) ? 2 : 0;
            cards.add(card);
        }
        java.util.Collections.rotate(cards, 6);
        rows.addAll(1, cards);
    }

    public static void register() {
        String[] palette={
                "fjord Фьорд b4dcef 215e87","apricot Абрикос ffd5c1 994561",
                "paper Бумага f8f2de 79523c","matcha Матча eef2cf 36644e",
                "coral Коралл ffd7d9 9e3758","ink Чернила e9edf4 344458",
                "desert Дюны ffe6ba 8b4823","mint Мята c3f6eb 12686b",
                "aurora Сияние 101935 186968","orbit Орбита 100e2b 56409f",
                "metro Ретровейв 131634 834083","oled OLED 000000 33373f",
                "city Неон 101831 225f9a","lagoon Лагуна 042938 066b6e",
                "plum Слива 24172f 863f6d","signal Сигнал 151910 42612b","citron Цитрон fff7b5 48621f","iris Ирис e7dcff 614298","shell Перламутр fbe5dc 864265","cherry Вишня 210911 92213e","ember Угли 16120f 993909","peacock Павлин 041a24 00645f"
            };
        for (int i = 0; i < palette.length; i++) {
            String[] parts = palette[i].split(" ");
            backgrounds[i] = 0xff000000 | Integer.parseInt(parts[2], 16);
            outgoing[i] = 0xff000000 | Integer.parseInt(parts[3], 16);
            presets[i] = Theme.registerClientTheme(parts[1], "cc_" + parts[0] + ".attheme",
                    10 + i, dark(i), backgrounds[i], incoming(i), outgoing[i]);
        }
    }
}
