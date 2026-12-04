/*
 * This file is a part of Budget with Envelopes.
 * Copyright 2013 Michael Howell <michael@notriddle.com>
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

import android.app.ActionBar;
import android.app.DialogFragment;
import android.app.Fragment;
import android.app.FragmentManager;
import android.app.FragmentTransaction;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.TypedValue;
import androidx.activity.OnBackPressedCallback;
import androidx.drawerlayout.widget.DrawerLayout;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;

public class EnvelopesActivity extends LockedActivity
                               implements OkFragment.OnDismissListener,
                                          ListView.OnItemClickListener,
                                          ColorFragment.OnColorChangeListener {

    ListView mNavDrawer;
    NavAdapter mNavAdapter;
    DrawerLayout mDrawerLayout;
    boolean mDrawerIndicatorEnabled;
    ColorDrawable mActionBarColor;
    View mCustomActionBarView;
    int mColor;
    private final OnBackPressedCallback budgetBack = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            navigateBack();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity);
        setupActionBarBackground();
        setupDrawer();
        getOnBackPressedDispatcher().addCallback(this, budgetBack);

        if (state == null) {
            final Intent i = getIntent();
            final Bundle args = i.getExtras();
            final Uri data = i.getData();
            boolean fromWidget = data != null && "fragment".equals(data.getScheme())
                && EnvelopeDetailsFragment.class.getName().equals(data.getHost())
                && args != null && args.containsKey("com.notriddle.budget.envelope");
            topFragment(fromWidget ? EnvelopeDetailsFragment.class : EnvelopesFragment.class,
                FragmentTransaction.TRANSIT_FRAGMENT_FADE, fromWidget ? args : null);
        } else {
            configureFragment(
                getFragmentManager().findFragmentById(R.id.content_frame)
            );
        }
    }

    private void setupActionBarBackground() {
        mColor = getColor(R.color.actionBarBackground);
        mActionBarColor = new ColorDrawable(mColor);
        getActionBar().setBackgroundDrawable(mActionBarColor);
    }

    private void setupDrawer() {
        mNavDrawer = (ListView) findViewById(R.id.left_drawer);
        mNavAdapter = new NavAdapter(this);
        mNavDrawer.setAdapter(mNavAdapter);
        mNavDrawer.setOnItemClickListener(this);
        mDrawerLayout = (DrawerLayout) findViewById(R.id.drawer_layout);
        mDrawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override public void onDrawerClosed(View v) {
                ActionBar ab = getActionBar();
                ab.setTitle(getTitle());
                updateHomeIndicator();
                updateBackCallback();
                invalidateOptionsMenu();
                if (mCustomActionBarView != null) {
                    ab.setCustomView(mCustomActionBarView);
                    ab.setDisplayShowTitleEnabled(false);
                    ab.setDisplayShowCustomEnabled(true);
                }
            }
            @Override public void onDrawerSlide(View v, float off) {
                int allIn = mColor;
                int allOut = getColor(R.color.actionBarBackground);
                int result = Color.rgb(
                    (int)(Color.red(allIn)*(1-off) + Color.red(allOut)*off),
                    (int)(Color.green(allIn)*(1-off) + Color.green(allOut)*off),
                    (int)(Color.blue(allIn)*(1-off) + Color.blue(allOut)*off)
                );
                mActionBarColor.setColor(result);
            }
            @Override public void onDrawerOpened(View v) {
                ActionBar ab = getActionBar();
                ab.setTitle(getString(R.string.app_name));
                updateHomeIndicator();
                updateBackCallback();
                invalidateOptionsMenu();
                if (mCustomActionBarView != null) {
                    ab.setDisplayShowTitleEnabled(true);
                    ab.setDisplayShowCustomEnabled(false);
                    ab.setCustomView(null);
                }
            }
        });
        getActionBar().setDisplayHomeAsUpEnabled(true);
    }

    private int actionBarForeground() {
        int background = mDrawerLayout.isDrawerOpen(mNavDrawer)
            ? getColor(R.color.actionBarBackground) : mColor;
        return background == getColor(R.color.actionBarBackground)
            ? getColor(R.color.foreground) : Util.envelopeForeground(this, background);
    }

    private void updateHomeIndicator() {
        ActionBar bar = getActionBar();
        Drawable icon;
        if (mDrawerIndicatorEnabled) {
            icon = getDrawable(R.drawable.ic_drawer);
            bar.setHomeActionContentDescription(mDrawerLayout.isDrawerOpen(mNavDrawer)
                ? R.string.drawerClose_button : R.string.drawerOpen_button);
        } else {
            TypedValue themeIcon = new TypedValue();
            bar.getThemedContext().getTheme().resolveAttribute(
                android.R.attr.homeAsUpIndicator, themeIcon, true);
            icon = themeIcon.resourceId != 0
                ? bar.getThemedContext().getDrawable(themeIcon.resourceId) : null;
            bar.setHomeActionContentDescription(0);
        }
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(actionBarForeground());
            bar.setHomeAsUpIndicator(icon);
        } else {
            bar.setHomeAsUpIndicator(0);
        }
    }

    @Override public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
        mDrawerLayout.closeDrawers();
        topFragment(mNavAdapter.getItem(pos), FragmentTransaction.TRANSIT_FRAGMENT_FADE, null);
    }

    @Override public void onResume() {
        super.onResume();
        (new AsyncTask<Object, Object, Object>() {
            protected Object doInBackground(Object... o) {
                EnvelopesOpenHelper.playLog(EnvelopesActivity.this);
                return null;
            }
            protected void onPostExecute(Object o) {
                // do nothing.
            }
        }).execute();
    }

    @Override public void onDismiss() {
        navigateBack();
    }

    @Override public boolean onPrepareOptionsMenu(Menu menu) {
        boolean drawerOpen = mDrawerLayout.isDrawerOpen(mNavDrawer);
        int l = menu.size();
        for (int i = 0; i != l; ++i) {
            MenuItem item = menu.getItem(i);
            item.setVisible(!drawerOpen);
            if (item.getIcon() != null) {
                item.getIcon().mutate().setTint(actionBarForeground());
            }
        }
        return super.onPrepareOptionsMenu(menu);
    }

    public void topFragment(Class<?> cls, int transition, Bundle args) {
        Fragment frag = Fragment.instantiate(
            this,
            cls.getName(),
            args
        );
        FragmentManager fragmentManager = getFragmentManager();
        fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fragmentManager.beginTransaction()
         .replace(R.id.content_frame, frag)
         .setTransition(transition)
         .commit();
        fragmentManager.executePendingTransactions();
        configureFragment(frag);
    }

    public void switchFragment(Class<?> cls, String name, Bundle args) {
        Fragment frag = Fragment.instantiate(
            this,
            cls.getName(),
            args
        );
        FragmentManager fragmentManager = getFragmentManager();
        fragmentManager.beginTransaction()
         .replace(R.id.content_frame, frag)
         .addToBackStack(name)
         .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN)
         .commit();
        fragmentManager.executePendingTransactions();
        configureFragment(frag);
    }

    private boolean isHomeScreen() {
        return getFragmentManager().findFragmentById(R.id.content_frame)
            instanceof EnvelopesFragment;
    }

    private void updateBackCallback() {
        budgetBack.setEnabled(mDrawerLayout.isDrawerOpen(mNavDrawer)
            || getFragmentManager().getBackStackEntryCount() > 0
            || !isHomeScreen());
    }

    private void navigateBack() {
        FragmentManager fragmentManager = getFragmentManager();
        if (mDrawerLayout.isDrawerOpen(mNavDrawer)) {
            mDrawerLayout.closeDrawers();
        } else if (fragmentManager.getBackStackEntryCount() > 0) {
            fragmentManager.popBackStackImmediate();
            configureFragment(fragmentManager.findFragmentById(R.id.content_frame));
        } else if (!isHomeScreen()) {
            topFragment(EnvelopesFragment.class, FragmentTransaction.TRANSIT_FRAGMENT_CLOSE, null);
        }
    }

    private void configureFragment(Fragment frag) {
        ActionBar ab = getActionBar();
        updateBackCallback();
        if (frag instanceof TitleFragment) {
            TitleFragment tFrag = (TitleFragment)frag;
            setTitle(tFrag.getTitle());
            ab.setTitle(getTitle());
            boolean isTopLevel = false;
            for (int i = 0; i != mNavAdapter.getCount(); ++i) {
                if (mNavAdapter.getItem(i) == frag.getClass()) {
                    mNavDrawer.setItemChecked(i, true);
                    isTopLevel = true;
                    break;
                } else {
                    mNavDrawer.setItemChecked(i, false);
                }
            }
            mDrawerIndicatorEnabled = isTopLevel;
        } else {
            throw new Error("Top-level fragment must be a TitleFragment");
        }
        if (frag instanceof DialogFragment) {
            DialogFragment dFrag = (DialogFragment)frag;
            dFrag.setShowsDialog(false);
        }
        if (frag instanceof CustomActionBarFragment) {
            CustomActionBarFragment cFrag = (CustomActionBarFragment)frag;
            mCustomActionBarView = cFrag.onCreateActionBarView(getLayoutInflater());
            ab.setCustomView(mCustomActionBarView);
            ab.setDisplayShowTitleEnabled(false);
            ab.setDisplayShowCustomEnabled(true);
        } else {
            mCustomActionBarView = null;
            ab.setDisplayShowTitleEnabled(true);
            ab.setDisplayShowCustomEnabled(false);
            ab.setCustomView(null);
        }
        onColorChange(frag instanceof ColorFragment ? ((ColorFragment) frag).getColor() : 0);
    }

    @Override public void onColorChange(int color) {
        int background = getColor(R.color.actionBarBackground);
        mColor = color == 0 ? background : color;
        mActionBarColor.setColor(mDrawerLayout.isDrawerOpen(mNavDrawer) ? background : mColor);
        if (mCustomActionBarView instanceof TextView) {
            TextView title = (TextView) mCustomActionBarView;
            int foreground = Util.envelopeForeground(this, color);
            title.setTextColor(foreground);
            title.setHintTextColor(foreground);
        }
        updateHomeIndicator();
        invalidateOptionsMenu();
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case android.R.id.home:
                if (mDrawerLayout.isDrawerOpen(mNavDrawer)) {
                    mDrawerLayout.closeDrawer(mNavDrawer);
                } else if (mDrawerIndicatorEnabled) {
                    mDrawerLayout.openDrawer(mNavDrawer);
                } else {
                    navigateBack();
                }
                return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
