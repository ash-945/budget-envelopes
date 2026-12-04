package com.notriddle.budget;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import androidx.activity.ComponentActivity;

abstract class BudgetActivity extends ComponentActivity {
    static final String AMOLED_PREFERENCE = "com.notriddle.budget.amoled";

    @Override protected void attachBaseContext(Context base) {
        boolean amoled = PreferenceManager.getDefaultSharedPreferences(base)
            .getBoolean(AMOLED_PREFERENCE, false);
        Configuration override = new Configuration();
        override.uiMode = amoled ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        super.attachBaseContext(base.createConfigurationContext(override));
    }

    @Override public void setContentView(int layoutId) {
        super.setContentView(layoutId);
        if (Build.VERSION.SDK_INT >= 35) {
            boolean light = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO;
            int navigationAppearance = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(
                light ? navigationAppearance : 0, navigationAppearance);
            View content = findViewById(android.R.id.content);
            content.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets padding = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(padding.left, padding.top, padding.right, padding.bottom);
                return WindowInsets.CONSUMED;
            });
            content.requestApplyInsets();
        }
    }
}
