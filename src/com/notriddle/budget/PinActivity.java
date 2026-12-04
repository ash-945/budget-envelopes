/*
 * This file is a part of Budget with Envelopes.
 * Copyright 2013 Anatolij Zelenin <az@azapps.de>
 *
 * Budget is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Budget is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Budget. If not, see <http://www.gnu.org/licenses/>.
 */

package com.notriddle.budget;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.os.Parcelable;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.TextView.OnEditorActionListener;
import android.widget.Toast;

public class PinActivity extends BudgetActivity {
    private static final String LOCK_CHANNEL = "pin-lock";
    private EditText mPin;
    private SharedPreferences mPrefs;
    private PendingIntent mNextActivity;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mPrefs = PreferenceManager
                 .getDefaultSharedPreferences(getApplicationContext());

        Intent i = getIntent();
        if (!isWidgetConfiguration()) {
            mNextActivity = i.getParcelableExtra("com.notriddle.budget.NEXT_ACTIVITY");
        }

        if (!isWidgetConfiguration() && "com.notriddle.budget.LOCK".equals(i.getAction())) {
            lock();
        } else if (mPrefs.getString("com.notriddle.budget.pin", "").equals("")
                   || mPrefs.getBoolean("com.notriddle.budget.unlocked", false)) {
            finishSuccessful();
        } else {
            setContentView(R.layout.activity_pin);

            mPin = (EditText) findViewById(R.id.pin);
            mPin.setOnEditorActionListener(new OnEditorActionListener() {
                public boolean onEditorAction(TextView v, int actionId,
                        KeyEvent event) {
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        check();
                        return true;
                    }
                    return false;
                }
            });
        }
    }

    protected boolean isWidgetConfiguration() {
        return false;
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.ok, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.ok_menuItem:
                check();
                return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void check() {
        if (mPin.getText()
                 .toString()
                  .equals(mPrefs.getString("com.notriddle.budget.pin", ""))) {
            unlock();
        } else {
            Toast.makeText(getApplicationContext(), R.string.pin_toast_wrong,
                    Toast.LENGTH_LONG).show();
        }
    }

    private void finishSuccessful() {
        if (mNextActivity != null) {
            try {
                mNextActivity.send(this, 0, null);
            } catch (PendingIntent.CanceledException e) {
                Log.w("Budget", "The activity to unlock was canceled", e);
            }
        } else if (isWidgetConfiguration()) {
            int widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                AppWidgetManager manager = AppWidgetManager.getInstance(this);
                new WidgetProvider().onUpdate(this, manager, new int[] {widgetId});
                Intent result = new Intent();
                result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                setResult(RESULT_OK, result);
            }
        }
        finish();
    }

    private void unlock() {
        notify(this);
        mPrefs.edit()
               .putBoolean("com.notriddle.budget.unlocked", true)
               .apply();
        finishSuccessful();
    }

    private void lock() {
        NotificationManager nM = (NotificationManager)
                                 getSystemService(NOTIFICATION_SERVICE);
        nM.cancel(R.string.pin_notify);
        mPrefs.edit()
               .putBoolean("com.notriddle.budget.unlocked", false)
               .apply();
        finish();
    }

    private static void notify(Activity cntx) {
        SharedPreferences prefs
         = PreferenceManager
           .getDefaultSharedPreferences(cntx.getApplicationContext());
        if (prefs.getString("com.notriddle.budget.pin", "").equals("")) {
            return;
        }
        NotificationManager nM = cntx.getSystemService(NotificationManager.class);
        Notification.Builder nB;
        if (Build.VERSION.SDK_INT >= 26) {
            nM.createNotificationChannel(new NotificationChannel(LOCK_CHANNEL,
                cntx.getString(R.string.pin_notification_channel),
                NotificationManager.IMPORTANCE_LOW));
            nB = new Notification.Builder(cntx, LOCK_CHANNEL);
        } else {
            nB = new Notification.Builder(cntx);
        }
        nB.setSmallIcon(R.drawable.ic_notification);
        nB.setContentTitle(cntx.getText(R.string.app_name));
        nB.setContentText(cntx.getText(R.string.pin_notify));
        Intent i = new Intent(cntx, PinActivity.class);
        i.setAction("com.notriddle.budget.LOCK");
        PendingIntent pI = PendingIntent.getActivity(cntx, 0, i, PendingIntent.FLAG_IMMUTABLE);
        nB.setContentIntent(pI);
        nB.setDeleteIntent(pI);
        nB.setAutoCancel(true);
        nM.notify(R.string.pin_notify, nB.build());
    }

    public static boolean ensureUnlocked(Activity a) {
        SharedPreferences prefs
         = PreferenceManager
           .getDefaultSharedPreferences(a.getApplicationContext());
        
        boolean done
         = prefs.getString("com.notriddle.budget.pin", "").equals("")
           || prefs.getBoolean("com.notriddle.budget.unlocked", false);

        if (!done) {
            Intent i = new Intent(a, PinActivity.class);
            Intent j = new Intent(a.getApplicationContext(), a.getClass());
            j.setData(a.getIntent().getData());
            j.putExtras(a.getIntent());
            PendingIntent pJ = PendingIntent.getActivity(a.getApplicationContext(), 0, j,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            i.putExtra("com.notriddle.budget.NEXT_ACTIVITY",
                       (Parcelable)pJ);
            a.startActivity(i);
        } else {
            notify(a);
        }

        return done;
    }
}
