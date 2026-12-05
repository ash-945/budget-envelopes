package com.notriddle.budget;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.SeekBar;
import java.util.Locale;
import java.util.regex.Pattern;

public class EnvelopeColorDialog extends DialogFragment {
    private static final String ENVELOPE_ID = "envelopeId";
    private static final String COLOR = "color";
    private static final String HSV = "hsv";
    private static final String HEX = "hex";
    private static final Pattern RGB_HEX = Pattern.compile("#?[0-9a-fA-F]{6}");
    private static final int DEFAULT_COLOR = 0xFF669933;

    private ColorWheelView wheel;
    private SeekBar brightness;
    private EditText hex;
    private GradientDrawable preview;
    private boolean updatingHex;
    private boolean validHex;

    static EnvelopeColorDialog newInstance(int id, int color) {
        EnvelopeColorDialog dialog = new EnvelopeColorDialog();
        Bundle args = new Bundle();
        args.putInt(ENVELOPE_ID, id);
        args.putInt(COLOR, color);
        dialog.setArguments(args);
        return dialog;
    }

    @Override public Dialog onCreateDialog(Bundle state) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
        Context context = builder.getContext();
        View content = LayoutInflater.from(context).inflate(R.layout.envelope_color_dialog, null);
        wheel = content.findViewById(R.id.color_wheel);
        brightness = content.findViewById(R.id.color_brightness);
        hex = content.findViewById(R.id.color_hex);
        View swatch = content.findViewById(R.id.color_preview);
        preview = new GradientDrawable();
        preview.setStroke(Math.round(context.getResources().getDisplayMetrics().density),
            context.getColor(R.color.cardDivider));
        swatch.setBackground(preview);

        int savedColor = getArguments().getInt(COLOR);
        wheel.setColor(savedColor == 0 ? DEFAULT_COLOR : savedColor);
        if (state != null && state.getFloatArray(HSV) != null) {
            wheel.setHsv(state.getFloatArray(HSV));
        }
        wheel.setOnColorChanged(this::refreshFromWheel);
        brightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (fromUser) {
                    wheel.setBrightness(value / 100f);
                    refreshFromWheel();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        hex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override public void afterTextChanged(Editable text) {
                if (!updatingHex) {
                    readHex(text.toString());
                }
            }
        });
        refreshFromWheel();
        if (state != null && state.containsKey(HEX)) {
            String savedHex = state.getString(HEX);
            setHexText(savedHex);
            validHex = RGB_HEX.matcher(savedHex).matches();
        }

        AlertDialog dialog = builder.setTitle(R.string.colorEnvelope_menuItem)
            .setView(content)
            .setPositiveButton(R.string.apply_color, (window, button) -> saveColor(wheel.getColor()))
            .setNeutralButton(R.string.clear_envelope_color, (window, button) -> saveColor(0))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    @Override public void onStart() {
        super.onStart();
        updateApplyButton();
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (wheel != null) {
            state.putFloatArray(HSV, wheel.getHsv());
            state.putString(HEX, hex.getText().toString());
        }
    }

    private void refreshFromWheel() {
        setHexText(String.format(Locale.ROOT, "#%06X", wheel.getColor() & 0xFFFFFF));
        validHex = true;
        refreshPreview();
    }

    private void setHexText(String text) {
        updatingHex = true;
        hex.setText(text);
        updatingHex = false;
    }

    private void readHex(String text) {
        validHex = RGB_HEX.matcher(text).matches();
        if (validHex) {
            String digits = text.startsWith("#") ? text.substring(1) : text;
            wheel.setColor(0xFF000000 | Integer.parseInt(digits, 16));
        }
        refreshPreview();
    }

    private void refreshPreview() {
        brightness.setProgress(Math.round(wheel.getBrightness() * 100));
        preview.setColor(wheel.getColor());
        updateApplyButton();
    }

    private void updateApplyButton() {
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog != null && dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(validHex);
        }
    }

    private void saveColor(int color) {
        Context context = getActivity();
        ContentValues values = new ContentValues();
        values.put("color", color);
        String id = Integer.toString(getArguments().getInt(ENVELOPE_ID));
        int changed;
        try (EnvelopesOpenHelper helper = new EnvelopesOpenHelper(context)) {
            SQLiteDatabase db = helper.getWritableDatabase();
            changed = db.update("envelopes", values, "_id = ?", new String[] {id});
        }
        if (changed > 0) {
            context.getContentResolver().notifyChange(EnvelopesOpenHelper.URI, null);
        }
    }
}
