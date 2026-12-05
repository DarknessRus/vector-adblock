package io.github.darknessrus.adblock;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public final class Hook implements IXposedHookLoadPackage {
    private volatile Blocklist list = new Blocklist.Builder().build();
    private final Set<Method> hooked = ConcurrentHashMap.newKeySet();
    private boolean installed;

    @Override
    public synchronized void handleLoadPackage(LoadPackageParam p) {
        if (installed || p.packageName.equals("android")
                || p.packageName.equals("io.github.darknessrus.adblock")) return;
        installed = true;

        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                start((Context) param.args[0]);
            }
        });

        XC_MethodHook dns = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String host = (String) param.args[0];
                if (list.blocked(host)) param.setThrowable(new UnknownHostException(host));
            }
        };
        XposedHelpers.findAndHookMethod(InetAddress.class, "getAllByName", String.class, dns);
        XposedHelpers.findAndHookMethod(InetAddress.class, "getByName", String.class, dns);

        XC_MethodHook page = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                if (url != null && url.startsWith("http") && list.blocked(Uri.parse(url).getHost()))
                    param.args[0] = "about:blank";
            }
        };
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, page);
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, Map.class, page);

        hookClient(WebViewClient.class);
        XposedHelpers.findAndHookMethod(WebView.class, "setWebViewClient", WebViewClient.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args[0] != null) hookClient(param.args[0].getClass());
                    }
                });
    }

    /** Apps override shouldInterceptRequest, so hook every override in the client's class chain. */
    private void hookClient(Class<?> start) {
        for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod("shouldInterceptRequest",
                        WebView.class, WebResourceRequest.class);
                if (!hooked.add(m)) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        WebResourceRequest r = (WebResourceRequest) param.args[1];
                        if (r != null && list.blocked(r.getUrl().getHost()))
                            param.setResult(new WebResourceResponse("text/plain", "utf-8",
                                    new ByteArrayInputStream(new byte[0])));
                    }
                });
            } catch (NoSuchMethodException ignored) {
                // this class does not override it
            }
        }
    }

    private void start(Context context) {
        File dir = new File(context.getFilesDir(), "vector_adblock");
        new Thread(() -> {
            try {
                if (!dir.isDirectory() && !dir.mkdirs()) return;
                list = Lists.load(dir);
                if (Lists.refresh(dir)) list = Lists.load(dir);
                XposedBridge.log("AdBlock: " + list.size() + " rules in " + context.getPackageName());
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }, "adblock-lists").start();
    }
}
