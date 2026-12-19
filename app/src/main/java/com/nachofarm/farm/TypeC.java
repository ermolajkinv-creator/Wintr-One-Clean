package com.nachofarm.farm;

import android.widget.TextView;
import android.view.WindowManager;

public abstract class TypeC {
    public static void a(WindowManager.LayoutParams params) {
        params.layoutInDisplayCutoutMode = 2;
    }

    public static void b(TextView view) {
        view.setAccessibilityHeading(true);
    }
}
