package com.suno.bitmapfix;

import android.graphics.Bitmap;
import android.media.MediaMetadata;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import java.lang.reflect.Method;

public final class SunoBitmapFixModule extends XposedModule {
    @Override
    public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        if ("com.suno.bitmapfix".equals(param.getPackageName())) return;
        try {
            Method putBitmap = MediaMetadata.Builder.class.getDeclaredMethod("putBitmap", String.class, Bitmap.class);
            hook(putBitmap).setId("bitmapfix-media-metadata-putbitmap")
                    .setPriority(PRIORITY_DEFAULT)
                    .intercept(chain -> {
                        Object raw = chain.getArg(1);
                        if (!(raw instanceof Bitmap)) return chain.proceed();
                        Bitmap source = (Bitmap) raw;
                        if (source.isRecycled() || source.getWidth() <= 0 || source.getHeight() <= 0
                                || source.getConfig() == Bitmap.Config.ARGB_8888) return chain.proceed();
                        Bitmap safeCopy;
                        try {
                            safeCopy = source.copy(Bitmap.Config.ARGB_8888, false);
                        } catch (RuntimeException | OutOfMemoryError error) {
                            safeCopy = null;
                        }
                        if (safeCopy == null) return chain.proceed();
                        return chain.proceed(new Object[]{chain.getArg(0), safeCopy});
                    });
        } catch (Throwable error) {
            log(6, "BitmapFix", "Unable to hook MediaMetadata.Builder.putBitmap", error);
        }
    }
}
