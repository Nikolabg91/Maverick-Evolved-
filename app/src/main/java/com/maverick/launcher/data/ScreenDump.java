package com.maverick.launcher.data;

import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Pomocni proces koji launcher pokrece preko lokalnog ADB-a ({@code app_process}, kao Injector), samo dok TV aplikacija
 * trazi profil ili menja kanal. Red sa brojem pritisne taj taster; na prazan red ispise trenutni ekran u istom obliku kao {@code uiautomator dump}, u jednom redu.
 * Zasto ne sam uiautomator: on ceka da se ekran smiri, pa uz sliku sa kanala jedno citanje traje i 3 sekunde.
 */
public final class ScreenDump {
    /** UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES: cuvar Home dugmeta ostaje ukljucen. */
    private static final int KEEP_SERVICES = 1;
    private static final int MAX_NODES = 600;

    public static void main(String[] args) throws Exception {
        Looper.prepareMainLooper();
        HandlerThread thread = new HandlerThread("ScreenDump");
        thread.start();
        Object connection = Class.forName("android.app.UiAutomationConnection").getConstructor().newInstance();
        UiAutomation ui = (UiAutomation) UiAutomation.class
                .getDeclaredConstructor(Looper.class, Class.forName("android.app.IUiAutomationConnection"))
                .newInstance(thread.getLooper(), connection);
        UiAutomation.class.getMethod("connect", int.class).invoke(ui, KEEP_SERVICES);
        System.out.println("READY");
        System.out.flush();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        String line;
        while ((line = in.readLine()) != null) {
            StringBuilder out = new StringBuilder();
            try {
                if (!line.trim().isEmpty()) {
                    press(ui, Integer.parseInt(line.trim()));
                    System.out.println();
                    System.out.flush();
                    continue;
                }
                AccessibilityNodeInfo root = ui.getRootInActiveWindow();
                if (root != null) append(root, out, new int[]{0});
            } catch (Exception ignored) {
                out.setLength(0);
            }
            System.out.println(out);
            System.out.flush();
        }
        System.exit(0);
    }

    private static void press(UiAutomation ui, int key) {
        long now = SystemClock.uptimeMillis();
        ui.injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0), true);
        ui.injectInputEvent(new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, key, 0), true);
    }

    private static void append(AccessibilityNodeInfo n, StringBuilder out, int[] count) {
        if (++count[0] > MAX_NODES || !n.isVisibleToUser()) return;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        out.append("<node text=\"").append(escape(n.getText()))
                .append("\" package=\"").append(escape(n.getPackageName()))
                .append("\" content-desc=\"").append(escape(n.getContentDescription()))
                .append("\" bounds=\"[").append(r.left).append(',').append(r.top).append("][").append(r.right).append(',').append(r.bottom).append("]\" />");
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) append(c, out, count);
        }
    }

    private static String escape(CharSequence s) {
        if (s == null) return "";
        return s.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replaceAll("[\\r\\n]+", " ");
    }
}
