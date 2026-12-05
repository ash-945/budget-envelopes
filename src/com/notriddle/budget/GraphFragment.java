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

import android.app.Fragment;
import android.app.LoaderManager.LoaderCallbacks;
import android.content.Context;
import android.content.Loader;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.AsyncTask;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.core.graphics.ColorUtils;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Currency;
import java.util.Date;
import java.util.concurrent.TimeUnit;

public class GraphFragment extends Fragment
                           implements LoaderCallbacks<Cursor>,
                                      TitleFragment {
    public static GraphFragment newInstance() {
        return new GraphFragment();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getLoaderManager().initLoader(0, null, this);
    }

    @Override public View onCreateView(LayoutInflater inflater,
                                       ViewGroup cont, Bundle state) {
        ImageView retVal = new ImageView(getActivity());

        int cardSpacing = getActivity().getResources()
                          .getDimensionPixelSize(R.dimen.cardSpacing);
        int cardPadding = getActivity().getResources()
                          .getDimensionPixelSize(R.dimen.cardPadding);
        int width = getActivity().getWindow().getWindowManager().getDefaultDisplay().getWidth()-2*(cardSpacing)-2*(cardPadding);
        int height = getActivity().getResources()
                     .getDimensionPixelSize(R.dimen.graphHeight);

        ViewGroup.LayoutParams params = new ViewGroup.LayoutParams(width, height);
        retVal.setLayoutParams(params);

        return retVal;
    }

    @Override public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        Context context = getActivity();
        String history = PreferenceManager.getDefaultSharedPreferences(context)
            .getString(context.getString(R.string.graph_history_key), "");
        long cutoff = graphCutoff(System.currentTimeMillis(), history);
        SQLiteLoader retVal = new SQLiteLoader(
            context,
            new EnvelopesOpenHelper(context),
            "SELECT (SELECT sum(l2.cents) FROM log AS l2 "
                + "WHERE l2.envelope = l.envelope AND l2.time <= l.time), "
                + "e._id, e.color, l.time, e.name, l.cents "
                + "FROM log AS l JOIN envelopes AS e ON e._id = l.envelope "
                + "WHERE e.color <> 0 AND l.time > " + cutoff + " ORDER BY e._id, l.time ASC"
        );
        retVal.setNotificationUri(EnvelopesOpenHelper.URI);
        return retVal;
    }

    private static long graphCutoff(long now, String history) {
        Calendar cutoff = Calendar.getInstance();
        cutoff.setTimeInMillis(now);
        switch (history) {
            case "1_week":
                cutoff.add(Calendar.WEEK_OF_YEAR, -1);
                break;
            case "1_month":
                cutoff.add(Calendar.MONTH, -1);
                break;
            case "2_months":
                cutoff.add(Calendar.MONTH, -2);
                break;
            case "3_months":
                cutoff.add(Calendar.MONTH, -3);
                break;
            case "1_year":
                cutoff.add(Calendar.YEAR, -1);
                break;
            default:
                return now - TimeUnit.DAYS.toMillis(60);
        }
        return cutoff.getTimeInMillis();
    }

    @Override public void onLoadFinished(Loader<Cursor> ldr, final Cursor data) {

        final int cardSpacing = getActivity().getResources()
                                .getDimensionPixelSize(R.dimen.cardSpacing);
        final int cardPadding = getActivity().getResources()
                                .getDimensionPixelSize(R.dimen.cardPadding);
        final int textSize = cardPadding*2;
        final int width = getActivity().getWindow().getWindowManager().getDefaultDisplay().getWidth()-2*(cardSpacing)-2*(cardPadding);
        final int height = getActivity().getResources()
                           .getDimensionPixelSize(R.dimen.graphHeight);

        // The loader owns its cursor and can replace it while the chart is being rendered.
        MatrixCursor snapshot = new MatrixCursor(data.getColumnNames(), data.getCount());
        data.moveToPosition(-1);
        while (data.moveToNext()) {
            snapshot.addRow(new Object[] {data.getLong(0), data.getInt(1), data.getInt(2),
                data.getLong(3), data.getString(4), data.getLong(5)});
        }
        Context context = getActivity();
        (new AsyncTask<Object, Object, Bitmap>() {
            protected Bitmap doInBackground(Object... o) {
                try (MatrixCursor rows = snapshot) {
                    return generateBitmap(context, rows, cardPadding, textSize, width, height);
                }
            }
            protected void onPostExecute(Bitmap chart) {
                ImageView view = (ImageView)getView();
                if (view != null) {
                  view.setImageBitmap(chart);
                }
            }
        }).execute();

    }

    private Bitmap generateBitmap(Context context, Cursor data, int cardPadding, int textSize,
                                  int width, int height) {

        int l = data.getCount();
        data.moveToFirst();
        long maxCents = 0;
        long minCents = Long.MAX_VALUE;
        long maxTime = 0;
        long minTime = Long.MAX_VALUE;
        for (int i = 0; i != l; ++i) {
            long cents = data.getLong(0);
            if (cents > maxCents) maxCents = cents;
            if (cents < minCents) minCents = cents;
            long time = data.getLong(3);
            if (time > maxTime) maxTime = time;
            if (time < minTime) minTime = time;
            data.moveToNext();
        }

        Bitmap chart = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        );
        Canvas chartCanvas = new Canvas(chart);
        chartCanvas.drawColor(Color.TRANSPARENT);
        int foreground = context.getColor(R.color.foreground);
        int graphBackground = context.getColor(R.color.cardBackground);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setColor(foreground);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTextSize(textSize);
        Paint tickLabel = new Paint(pen);
        tickLabel.setTextAlign(Paint.Align.RIGHT);
        tickLabel.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
            11, context.getResources().getDisplayMetrics()));
        Paint.FontMetrics labelMetrics = tickLabel.getFontMetrics();
        float labelHeight = labelMetrics.descent - labelMetrics.ascent;
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        brush.setDither(true);
        brush.setHinting(Paint.HINTING_ON);
        brush.setStyle(Paint.Style.STROKE);
        float stroke = context.getResources().getDimension(R.dimen.graphStroke);
        brush.setStrokeWidth(stroke);
        float plotTop = labelHeight / 2 + stroke;
        float plotRight = width - stroke;
        float plotBottom = height - textSize - cardPadding - labelHeight / 2;
        float plotHeight = plotBottom - plotTop;
        double lower = l == 0 ? 0 : minCents;
        double upper = l == 0 ? 100 : maxCents;
        if (lower == 0 && upper == 0) {
            upper = 100;
        } else if (lower == upper) {
            double padding = Math.max(2, Math.abs(lower) * 0.05);
            lower -= padding;
            upper += padding;
        }
        int targetIntervals = Math.max(1, Math.min(4, (int)(plotHeight / (2 * labelHeight))));
        double step = balanceTickStep((upper - lower) / targetIntervals);
        double firstTick = Math.floor(lower / step);
        double lastTick = Math.ceil(upper / step);
        int intervalCount = (int)(lastTick - firstTick);
        double plotMin = firstTick * step;
        double plotMax = lastTick * step;

        NumberFormat currency = NumberFormat.getCurrencyInstance();
        currency.setCurrency(Currency.getInstance("USD"));
        int fractionDigits = step % 100 == 0 ? 0 : 2;
        currency.setMinimumFractionDigits(fractionDigits);
        currency.setMaximumFractionDigits(fractionDigits);
        String[] tickLabels = new String[intervalCount + 1];
        float labelWidth = 0;
        for (int i = 0; i <= intervalCount; ++i) {
            String label = currency.format((firstTick + i) * step / 100);
            tickLabels[i] = label;
            labelWidth = Math.max(labelWidth, tickLabel.measureText(label));
        }

        float tickLength = cardPadding / 2f;
        float plotLeft = textSize + cardPadding + labelWidth + tickLength;
        float plotWidth = plotRight - plotLeft;
        if (plotWidth <= 0 || plotHeight <= 0) {
            return chart;
        }
        Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
        int axisColor = context.getColor(R.color.graphAxis);
        axis.setStrokeWidth(context.getResources().getDisplayMetrics().density);
        float labelBaseline = -(labelMetrics.ascent + labelMetrics.descent) / 2;
        int gridColor = ColorUtils.blendARGB(axisColor, graphBackground, 0.55f);
        for (int i = 0; i <= intervalCount; ++i) {
            float y = balanceY((firstTick + i) * step, plotMin, plotMax, plotBottom, plotHeight);
            axis.setColor(gridColor);
            chartCanvas.drawLine(plotLeft, y, plotRight, y, axis);
            axis.setColor(axisColor);
            chartCanvas.drawLine(plotLeft - tickLength, y, plotLeft, y, axis);
            chartCanvas.drawText(tickLabels[i], plotLeft - tickLength - cardPadding / 2f,
                y + labelBaseline, tickLabel);
        }
        chartCanvas.drawLine(plotLeft, plotTop, plotLeft, plotBottom, axis);
        chartCanvas.drawLine(plotLeft, plotBottom, plotRight, plotBottom, axis);

        int currentEnvelope = -1;
        Path currentPath = null;
        double duration = Math.max(1d, maxTime - (double) minTime);
        chartCanvas.save();
        chartCanvas.clipRect(plotLeft - stroke / 2, plotTop - stroke / 2,
            plotRight + stroke / 2, plotBottom + stroke / 2);
        data.moveToFirst();
        for (int i = 0; i != l; ++i) {
            int envelope = data.getInt(1);
            long cents = data.getLong(0);
            long time = data.getLong(3);
            float pointHeight = balanceY(cents, plotMin, plotMax, plotBottom, plotHeight);
            float pointPosition = plotLeft + (float)((time - (double) minTime)
                * plotWidth / duration);
            if (envelope != currentEnvelope) {
                if (currentPath != null) {
                    currentPath.rLineTo(plotWidth, 0);
                    chartCanvas.drawPath(currentPath, brush);
                }
                int color = ColorUtils.compositeColors(data.getInt(2), graphBackground);
                if (ColorUtils.calculateContrast(color, graphBackground) < 3) {
                    color = ColorUtils.blendARGB(color, foreground, 0.55f);
                }
                brush.setColor(color);
                currentEnvelope = envelope;
                currentPath = new Path();
                long transactionCents = data.getLong(5);
                if (transactionCents != cents) {
                    currentPath.moveTo(plotLeft, pointHeight);
                    currentPath.lineTo(pointPosition, pointHeight);
                } else {
                    currentPath.moveTo(pointPosition, pointHeight);
                }
            } else {
                currentPath.lineTo(pointPosition, pointHeight);
            }
            data.moveToNext();
        }
        if (currentPath != null) {
            currentPath.rLineTo(plotWidth, 0);
            chartCanvas.drawPath(currentPath, brush);
        }
        chartCanvas.restore();
        Path side = new Path();
        side.moveTo(textSize, plotBottom);
        side.lineTo(textSize, plotTop);
        chartCanvas.drawTextOnPath(context.getString(R.string.envelopeDetails_balance), side, 0, 0, pen);
        Path bottom = new Path();
        bottom.moveTo(0, height-cardPadding);
        bottom.lineTo(width, height-cardPadding);
        chartCanvas.drawTextOnPath(context.getString(R.string.graph_time), bottom, 0, 0, pen);
        if (maxTime != 0) {
            Date maxTimeD = new Date(maxTime);
            Date minTimeD = new Date(minTime);
            DateFormat timeFormat
             = android.text.format.DateFormat.getDateFormat(context);
            pen.setTextAlign(Paint.Align.LEFT);
            chartCanvas.drawTextOnPath(timeFormat.format(minTimeD), bottom, 0, 0, pen);
            pen.setTextAlign(Paint.Align.RIGHT);
            chartCanvas.drawTextOnPath(timeFormat.format(maxTimeD), bottom, 0, 0, pen);
        }

        return chart;
    }

    private static double balanceTickStep(double idealStep) {
        double magnitude = Math.pow(10, Math.floor(Math.log10(Math.max(1, idealStep))));
        if (idealStep <= magnitude) return magnitude;
        if (idealStep <= 2 * magnitude) return 2 * magnitude;
        if (idealStep <= 5 * magnitude) return 5 * magnitude;
        return 10 * magnitude;
    }

    private static float balanceY(double cents, double min, double max, float bottom, float height) {
        return bottom - (float)((cents - min) / (max - min) * height);
    }

    @Override public void onLoaderReset(Loader<Cursor> ldr) {
        // Do nothing.
    }

    @Override public String getTitle() {
        return getActivity().getString(R.string.graph_name);
    }
};

