package com.suno.bitmapfix;

import android.graphics.Bitmap;
import android.media.MediaMetadata;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

import java.lang.reflect.Method;

/**
 * BitmapFix: prevents MediaMetadata.Builder from receiving an invalid/recycled
 * artwork bitmap and gives it an independent ARGB_8888 copy when possible.
 *
 * The target process list is controlled by Vector's dynamic scope. This module
 * deliberately does not maintain or auto-populate its own package list.
 */
public final class SunoBitmapFixModule extends XposedModule {
    private static final String TAG = "BitmapFix";

    @Override
    public void onModuleLoaded() {
        log(4, TAG, "Bitmap safety module loaded; waiting for selected app processes");
    }

    @Override
    public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        final String packageName = param.getPackageName();
        if ("com.suno.bitmapfix".equals(packageName)) {
            return;
        }

        try {
            Method putBitmap = MediaMetadata.Builder.class.getDeclaredMethod(
                    "putBitmap", String.class, Bitmap.class);

            hook(putBitmap)
                    .setId("bitmapfix-media-metadata-putbitmap")
                    .setPriority(PRIORITY_DEFAULT)
                    .intercept(chain -> {
                        Object raw = chain.getArg(1);
                        if (raw == null) {
                            return chain.proceed();
                        }
                        if (!(raw instanceof Bitmap)) {
                            return chain.proceed(new Object[]{chain.getArg(0), null});
                        }

                        Bitmap source = (Bitmap) raw;

                        // A recycled Bitmap must never be passed into framework metadata.
                        try {
                            if (source.isRecycled()
                                    || source.getWidth() <= 0
                                    || source.getHeight() <= 0) {
                                log(5, TAG, "Discarded invalid/recycled artwork Bitmap in "
                                        + packageName);
                                return chain.proceed(new Object[]{chain.getArg(0), null});
                            }
                        } catch (RuntimeException error) {
                            log(5, TAG, "Discarded unreadable artwork Bitmap in "
                                    + packageName);
                            return chain.proceed(new Object[]{chain.getArg(0), null});
                        }

                        // Copy the artwork so the metadata object does not depend on
                        // the caller later recycling or mutating its original Bitmap.
                        final Bitmap safeCopy;
                        try {
                            safeCopy = source.copy(Bitmap.Config.ARGB_8888, false);
                        } catch (RuntimeException | OutOfMemoryError error) {
                            log(5, TAG, "Bitmap copy failed; dropping artwork safely in "
                                    + packageName);
                            return chain.proceed(new Object[]{chain.getArg(0), null});
                        }

                        if (safeCopy == null || safeCopy.isRecycled()) {
                            return chain.proceed(new Object[]{chain.getArg(0), null});
                        }

                        log(3, TAG, "Bitmap copied safely for " + packageName);
                        return chain.proceed(new Object[]{chain.getArg(0), safeCopy});
                    });

            log(4, TAG, "Bitmap safety hook installed for " + packageName);
        } catch (Throwable error) {
            log(6, TAG, "Unable to install Bitmap safety hook for " + packageName, error);
        }
    }
}
