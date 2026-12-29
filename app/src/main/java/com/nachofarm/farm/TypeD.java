package com.nachofarm.farm;

import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

public abstract class TypeD {
    public static int a() { return WindowInsets.Type.systemBars(); }
    public static WindowInsetsController b(Window window) { return window.getInsetsController(); }
    public static void c(WindowInsetsController controller) { controller.setSystemBarsBehavior(2); }
    public static void d(WindowInsetsController controller, int types) { controller.hide(types); }
}
