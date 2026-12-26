package lagoon;

import android.app.Activity;
import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import org.telegram.messenger.UserConfig;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class ProfileBanner {
    private static final String TAG = "lagoonProfileBannerPicker";
    private static final int REQUEST = 72;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static final Map<Integer, ArrayList<WeakReference<View>>> WATCHERS = new HashMap<>();
    private static final int KEY = 0x7f0b7a31;

    private ProfileBanner() {}

    // Distinct storage and subscriptions for the two profile surfaces.
    private static final int INFO_CARD = 1 << 20;

    public static void loadInfo(View owner, int account, Consumer<Bitmap> callback) {
        load(owner, account | INFO_CARD, callback);
    }

    public static void chooseInfo(Activity activity, int account, boolean hasImage) {
        if (activity == null) return;
        int slot = account | INFO_CARD;
        if (!hasImage) {
            pick(activity, slot);
            return;
        }
        new android.app.AlertDialog.Builder(activity)
            .setTitle("Фон карточки «О себе»")
            .setItems(new String[]{"Заменить фото", "Убрать фото"}, (dialog, index) -> {
                if (index == 0) pick(activity, slot);
                else remove(activity, slot);
            }).show();
    }

    private static long userId(int account) { return UserConfig.getInstance(account & ~INFO_CARD).getClientUserId(); }

    private static File file(Context context, int account, long userId) {
        return new File(new File(context.getFilesDir(), (account & INFO_CARD) != 0 ? "lagoon_profile_info" : "lagoon_profile_banners"), "user_" + userId + ".jpg");
    }

    public static void pick(Activity activity, int account) {
        if (activity == null) return;
        try {
            android.app.FragmentManager fm = activity.getFragmentManager();
            Picker picker = (Picker) fm.findFragmentByTag(TAG);
            if (picker == null) {
                picker = new Picker();
                picker.setArguments(Picker.args(account));
                fm.beginTransaction().add(picker, TAG).commitNow();
            } else picker.setAccount(account);
            picker.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQUEST);
        } catch (Exception error) {
            Toast.makeText(activity, "Не удалось открыть выбор изображения", Toast.LENGTH_SHORT).show();
        }
    }

    public static void remove(Activity activity, int account) {
        if (activity == null) return;
        final long id = userId(account);
        WORK.execute(() -> {
            File target = file(activity.getApplicationContext(), account, id);
            File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
            tmp.delete();
            target.delete();
            MAIN.post(() -> notifyChanged(account));
        });
    }

    public static void load(View owner, int account, Consumer<Bitmap> callback) {
        if (owner == null || callback == null) return;
        Subscription old = (Subscription) owner.getTag(KEY);
        if (old != null) old.detach();
        Subscription sub = new Subscription(owner, account, callback);
        owner.setTag(KEY, sub);
        owner.addOnAttachStateChangeListener(sub);
        if (owner.isAttachedToWindow()) sub.attach();
    }

    private static final class Subscription implements View.OnAttachStateChangeListener {
        final WeakReference<View> view;
        final int account;
        final Consumer<Bitmap> callback;
        boolean attached;
        Subscription(View owner, int account, Consumer<Bitmap> callback) {
            view = new WeakReference<>(owner); this.account = account; this.callback = callback;
        }
        void attach() {
            View v = view.get(); if (v == null || attached) return;
            attached = true;
            synchronized (WATCHERS) {
                ArrayList<WeakReference<View>> list = WATCHERS.computeIfAbsent(account, k -> new ArrayList<>());
                list.add(new WeakReference<>(v));
            }
            if (v.isAttachedToWindow()) read(v);
        }
        void detach() {
            View v = view.get();
            onViewDetachedFromWindow(v);
            if (v != null) v.removeOnAttachStateChangeListener(this);
        }
        void read(View v) {
            Context app = v.getContext().getApplicationContext();
            long id;
            try { id = userId(account); } catch (Exception e) { callback.accept(null); return; }
            WORK.execute(() -> {
                Bitmap bitmap = null;
                try { if (userId(account) == id) bitmap = BitmapFactory.decodeFile(file(app, account, id).getAbsolutePath()); } catch (Exception ignored) {}
                Bitmap result = bitmap;
                MAIN.post(() -> {
                    if (attached && view.get() == v && v.isAttachedToWindow() && v.getTag(KEY) == this
                            && id != 0 && userId(account) == id) callback.accept(result);
                });
            });
        }
        @Override public void onViewAttachedToWindow(View v) { attach(); }
        @Override public void onViewDetachedFromWindow(View v) {
            attached = false;
            synchronized (WATCHERS) {
                ArrayList<WeakReference<View>> list = WATCHERS.get(account);
                if (list != null) { list.removeIf(ref -> ref.get() == null || ref.get() == v); if (list.isEmpty()) WATCHERS.remove(account); }
            }
        }
    }

    private static void notifyChanged(int account) {
        ArrayList<View> views = new ArrayList<>();
        synchronized (WATCHERS) {
            ArrayList<WeakReference<View>> list = WATCHERS.get(account);
            if (list != null) {
                Iterator<WeakReference<View>> it = list.iterator();
                while (it.hasNext()) { View v = it.next().get(); if (v == null) it.remove(); else if (v.isAttachedToWindow()) views.add(v); }
                if (list.isEmpty()) WATCHERS.remove(account);
            }
        }
        for (View v : views) { Subscription s = (Subscription) v.getTag(KEY); if (s != null) s.read(v); }
    }

    public static class Picker extends Fragment {
        private int account;
        private long uid;
        public Picker() {}
        static android.os.Bundle args(int account) { android.os.Bundle b = new android.os.Bundle(); b.putInt("account", account); b.putLong("uid", userId(account)); return b; }
        void setAccount(int value) { account = value; uid = userId(value); if (getArguments() != null) getArguments().putAll(args(value)); }
        @Override public void onCreate(android.os.Bundle state) {
            super.onCreate(state);
            if (getArguments() != null) { account = getArguments().getInt("account", -1); uid = getArguments().getLong("uid", 0); }
        }
        @Override public void onActivityResult(int requestCode, int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (requestCode != REQUEST || resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
            Activity activity = getActivity(); if (activity == null) return;
            final int selectedAccount = account;
            final long selectedUid = uid;
            final Context app = activity.getApplicationContext();
            final Uri uri = data.getData();
            WORK.execute(() -> {
                File target = file(app, selectedAccount, selectedUid), tmp = new File(target.getParentFile(), target.getName() + ".tmp");
                try {
                    if (selectedAccount < 0 || userId(selectedAccount) != selectedUid) throw new java.io.IOException("account changed");
                    File dir = target.getParentFile(); if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException();
                    BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
                    try (InputStream in = app.getContentResolver().openInputStream(uri)) { if (in == null) throw new java.io.IOException(); BitmapFactory.decodeStream(in, null, bounds); }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new java.io.IOException();
                    int sample = 1; while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > 1440) sample *= 2;
                    BitmapFactory.Options opts = new BitmapFactory.Options(); opts.inSampleSize = sample;
                    Bitmap bitmap;
                    try (InputStream in = app.getContentResolver().openInputStream(uri)) { bitmap = BitmapFactory.decodeStream(in, null, opts); }
                    if (bitmap == null) throw new java.io.IOException();
                    int orientation = android.media.ExifInterface.ORIENTATION_NORMAL;
                    try (InputStream in = app.getContentResolver().openInputStream(uri)) { if (in != null) orientation = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL); }
                    android.graphics.Matrix matrix = new android.graphics.Matrix();
                    switch (orientation) {
                        case android.media.ExifInterface.ORIENTATION_ROTATE_90: matrix.setRotate(90); break;
                        case android.media.ExifInterface.ORIENTATION_ROTATE_180: matrix.setRotate(180); break;
                        case android.media.ExifInterface.ORIENTATION_ROTATE_270: matrix.setRotate(270); break;
                        case android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.setScale(-1, 1); break;
                        case android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.setScale(1, -1); break;
                        case android.media.ExifInterface.ORIENTATION_TRANSPOSE: matrix.setRotate(90); matrix.postScale(-1, 1); break;
                        case android.media.ExifInterface.ORIENTATION_TRANSVERSE: matrix.setRotate(270); matrix.postScale(-1, 1); break;
                    }
                    Bitmap oriented = matrix.isIdentity() ? bitmap : Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                    if (oriented != bitmap) bitmap.recycle();
                    if (oriented.getWidth() > 1440 || oriented.getHeight() > 1440) {
                        float scale = 1440f / Math.max(oriented.getWidth(), oriented.getHeight());
                        Bitmap smaller = Bitmap.createScaledBitmap(oriented, Math.max(1, Math.round(oriented.getWidth() * scale)), Math.max(1, Math.round(oriented.getHeight() * scale)), true);
                        if (smaller != oriented) oriented.recycle(); oriented = smaller;
                    }
                    try (FileOutputStream out = new FileOutputStream(tmp)) { if (!oriented.compress(Bitmap.CompressFormat.JPEG, 88, out)) throw new java.io.IOException(); out.getFD().sync(); }
                    oriented.recycle();
                    if (userId(selectedAccount) != selectedUid || tmp.length() <= 0 || !tmp.renameTo(target)) throw new java.io.IOException();
                    MAIN.post(() -> notifyChanged(selectedAccount));
                } catch (Exception error) { tmp.delete(); MAIN.post(() -> { Activity a = getActivity(); if (a != null) Toast.makeText(a, "Не удалось сохранить фото", Toast.LENGTH_SHORT).show(); }); }
            });
        }
    }
}
