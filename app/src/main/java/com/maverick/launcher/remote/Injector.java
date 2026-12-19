package com.maverick.launcher.remote;

import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.text.Normalizer;

/**
 * Pomocni proces koji launcher pokrece preko lokalnog ADB-a kao "shell" korisnik:
 * {@code CLASSPATH=<apk> app_process /system/bin com.maverick.launcher.remote.Injector}.
 * Cita komande sa stdin-a (jedna po liniji) i ubacuje tastere u sistem bez kasnjenja
 * (isti princip kao scrcpy). Komande: D/R/U/K kod (dole/ponavljanje/gore/klik), T tekst.
 */
public final class Injector {
    private static Object manager;
    private static Method inject;

    public static void main(String[] args) throws Exception {
        Looper.prepareMainLooper();
        try {
            Class<?> c = Class.forName("android.hardware.input.InputManagerGlobal");
            manager = c.getMethod("getInstance").invoke(null);
            inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        } catch (Exception e) {
            Class<?> c = Class.forName("android.hardware.input.InputManager");
            Method gi = c.getDeclaredMethod("getInstance");
            gi.setAccessible(true);
            manager = gi.invoke(null);
            inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        }
        KeyCharacterMap kcm = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);
        long[] downTime = new long[512];
        int[] repeat = new int[512];
        System.out.println("READY");
        System.out.flush();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isEmpty()) continue;
            try {
                char cmd = line.charAt(0);
                String arg = line.length() > 2 ? line.substring(2) : "";
                long now = SystemClock.uptimeMillis();
                switch (cmd) {
                    case 'D': {
                        int code = Integer.parseInt(arg.trim()) & 511;
                        downTime[code] = now; repeat[code] = 0;
                        key(KeyEvent.ACTION_DOWN, code, now, now, 0, 0);
                        break;
                    }
                    case 'R': {
                        int code = Integer.parseInt(arg.trim()) & 511;
                        if (downTime[code] == 0) downTime[code] = now;
                        int r = ++repeat[code];
                        key(KeyEvent.ACTION_DOWN, code, downTime[code], now, r, r == 1 ? KeyEvent.FLAG_LONG_PRESS : 0);
                        break;
                    }
                    case 'U': {
                        int code = Integer.parseInt(arg.trim()) & 511;
                        long dt = downTime[code] == 0 ? now : downTime[code];
                        key(KeyEvent.ACTION_UP, code, dt, now, 0, 0);
                        downTime[code] = 0; repeat[code] = 0;
                        break;
                    }
                    case 'K': {
                        int code = Integer.parseInt(arg.trim());
                        key(KeyEvent.ACTION_DOWN, code, now, now, 0, 0);
                        key(KeyEvent.ACTION_UP, code, now, now, 0, 0);
                        break;
                    }
                    case 'T':
                        type(kcm, arg);
                        break;
                    default:
                        break;
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void key(int action, int code, long down, long time, int rep, int flags) throws Exception {
        KeyEvent e = new KeyEvent(down, time, action, code, rep, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                flags | KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD);
        inject.invoke(manager, e, 0);
    }

    private static void type(KeyCharacterMap kcm, String text) throws Exception {
        for (int i = 0; i < text.length(); i++) {
            char[] one = new char[]{text.charAt(i)};
            KeyEvent[] events = kcm.getEvents(one);
            if (events == null) {
                // Slova koja virtuelna tastatura nema (š, đ, ć...): posalji osnovno slovo.
                String plain = Normalizer.normalize(new String(one), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                        .replace('đ', 'd').replace('Đ', 'D');
                if (plain.isEmpty()) continue;
                events = kcm.getEvents(plain.toCharArray());
                if (events == null) continue;
            }
            for (KeyEvent e : events) inject.invoke(manager, e, 0);
        }
    }
}
