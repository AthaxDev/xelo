package com.origin.launcher.dialogs;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;

public final class WorldEdit {
    private static native boolean enable(boolean enabled);
    public static native void action(int action);
    public static native String status();
    private static native int lines(float[] frame);
    private static Outline outline;

    public static boolean active() { return outline != null; }

    static boolean start(Activity activity) {
        if (active()) return true;
        System.loadLibrary("xelo_worldedit");
        if (!enable(true)) return false;
        outline = new Outline(activity);
        ViewGroup root = activity.findViewById(android.R.id.content);
        root.addView(outline, new ViewGroup.LayoutParams(-1,-1));
        return true;
    }

    public static void stop() {
        if (!active()) return;
        enable(false);
        if (outline.getParent() instanceof ViewGroup parent) parent.removeView(outline);
        outline = null;
    }

    private static final class Outline extends View {
        private final float[] frame = new float[48];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Outline(Activity activity) {
            super(activity);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setColor(0xff00e5ff);
            paint.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
        }
        @Override protected void onDraw(Canvas canvas) {
            int count = lines(frame);
            for (int i=0; i<count; i+=2) {
                frame[i] *= getWidth();
                frame[i+1] *= getHeight();
            }
            canvas.drawLines(frame,0,count,paint);
            if(count>0) postInvalidateOnAnimation(); else postInvalidateDelayed(100);
        }
    }
}
