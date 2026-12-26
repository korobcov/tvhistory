package com.nsof.tvhistory;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shared main-thread handler and background executors so subsystems stop spawning raw threads. */
final class Io {

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final ExecutorService NET = Executors.newFixedThreadPool(4);
    static final ExecutorService IMG = Executors.newFixedThreadPool(4);

    static void ui(Runnable task) {
        if (task == null) return;
        MAIN.post(task);
    }

    static void ui(Runnable task, long delayMs) {
        if (task == null) return;
        MAIN.postDelayed(task, delayMs);
    }

    static void net(Runnable task) {
        if (task == null) return;
        NET.execute(task);
    }

    static void img(Runnable task) {
        if (task == null) return;
        IMG.execute(task);
    }

    private Io() {}
}
