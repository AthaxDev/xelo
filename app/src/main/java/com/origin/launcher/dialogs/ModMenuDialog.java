package com.origin.launcher.dialogs;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.origin.launcher.Launcher.inbuilt.overlay.InbuiltOverlayManager;
import com.origin.launcher.R;

public class ModMenuDialog {
    private static final String[] PAGES = {"Combat", "Motion", "World", "Visual", "Misc"};
    private static final int[] ICONS = {R.drawable.ic_menu_combat, R.drawable.ic_menu_motion,
            R.drawable.ic_menu_world, R.drawable.ic_menu_visual, R.drawable.ic_menu_misc};
    private final Activity activity;
    private Dialog dialog;
    private LinearLayout rail, panel;
    private int page = 1;
    private int spacing;

    public ModMenuDialog(Activity activity) {
        this.activity = activity;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    public void show() {
        if (isShowing()) return;
        InbuiltOverlayManager manager = InbuiltOverlayManager.getInstance();
        if (manager != null) manager.hideForModMenu();

        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOnDismissListener(d -> {
            InbuiltOverlayManager m = InbuiltOverlayManager.getInstance();
            if (m != null) m.showAfterModMenu();
        });
        FrameLayout root = new FrameLayout(activity);
        root.setOnClickListener(v -> hide());
        dialog.setContentView(root);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.getDecorView().setSystemUiVisibility(activity.getWindow().getDecorView().getSystemUiVisibility());
        window.setLayout(-1, -1);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (r-l == or-ol && b-t == ob-ot) return;
            int width = r-l, height = b-t;
            spacing = Math.max(4, Math.round(height * .026f));
            root.removeAllViews();
            int railWidth = Math.max(Math.round(width * .115f), spacing * 9);
            int panelWidth = Math.round(width * .31f);
            rail = column(root, railWidth, height - spacing * 2,
                    Gravity.LEFT | Gravity.TOP, 0xff121117);
            rail.setPadding(spacing / 2, spacing / 2, spacing / 2, spacing / 2);
            panel = column(root, panelWidth, height - spacing * 2,
                    Gravity.RIGHT | Gravity.TOP, 0xff201f25);
            panel.setPadding(spacing, spacing, spacing, spacing * 3);
            render(false);
            animateOpen(railWidth, panelWidth);
        });
        dialog.show();
    }

    private void animateOpen(int railWidth, int panelWidth) {
        DecelerateInterpolator interpolator = new DecelerateInterpolator();
        rail.setAlpha(0f);
        rail.setTranslationX(-railWidth * 0.35f);
        rail.animate().alpha(1f).translationX(0f).setDuration(240).setInterpolator(interpolator).start();

        panel.setAlpha(0f);
        panel.setTranslationX(panelWidth * 0.25f);
        panel.animate().alpha(1f).translationX(0f).setDuration(240).setInterpolator(interpolator).start();
    }

    private LinearLayout column(FrameLayout root, int w, int h, int gravity, int color) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.setClickable(true);
        column.setBackground(shape(color, spacing));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w,h,gravity);
        params.setMargins(spacing,spacing,spacing,spacing);
        root.addView(column,params);
        return column;
    }

    private TextView text(String value, float size) {
        TextView label = new TextView(activity);
        label.setText(value);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setTextColor(0xffe8e6ef);
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return label;
    }

    private void render() {
        render(false);
    }

    private void render(boolean animateTabSwitch) {
        rail.removeAllViews();
        panel.removeAllViews();
        for (int i=0; i<PAGES.length; i++) {
            final int index=i;
            boolean selected = (i == page);
            LinearLayout tab = new LinearLayout(activity);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setContentDescription(PAGES[i]);
            tab.setSelected(selected);
            int tabPad = Math.max(2, spacing / 3);
            tab.setPadding(tabPad, tabPad, tabPad, tabPad);
            if (selected) {
                tab.setBackground(shape(0xff474354, spacing));
            }
            tab.setOnClickListener(v -> {
                if (page != index) {
                    page = index;
                    render(true);
                }
            });
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1, 0, 1);
            if (i < PAGES.length - 1) tabParams.bottomMargin = Math.max(2, spacing / 3);
            rail.addView(tab, tabParams);

            ImageView icon = new ImageView(activity);
            icon.setImageResource(ICONS[i]);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int inset = Math.max(2, Math.round(spacing * 0.35f));
            icon.setPadding(inset, inset, inset, inset);
            icon.setAlpha(selected ? 1f : 0.65f);
            tab.addView(icon, new LinearLayout.LayoutParams(Math.round(spacing * 5.2f), Math.round(spacing * 3.0f)));

            TextView label = text(PAGES[i], selected ? spacing * 1.15f : spacing * 0.95f);
            label.setGravity(Gravity.CENTER);
            label.setTextColor(selected ? 0xffe8e6ef : 0xff9895a4);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-2, -2);
            labelParams.topMargin = Math.max(1, spacing / 4);
            tab.addView(label, labelParams);

            if (animateTabSwitch && selected) {
                tab.setScaleX(0.90f);
                tab.setScaleY(0.90f);
                tab.setAlpha(0.7f);
                tab.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(200)
                        .setInterpolator(new OvershootInterpolator(1.2f))
                        .start();
            }
        }
        if (animateTabSwitch) {
            panel.setAlpha(0f);
            panel.setTranslationY(spacing * 0.8f);
            panel.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
        if (page == 2 && activity instanceof com.mojang.minecraftpe.MainActivity game &&
                game.usesModernGameRuntime()) {
            renderWorldEdit();
            return;
        }
        for (int i=0; i<5; i++) {
            int number=((page + PAGES.length - 1) % PAGES.length)*5+i+1;
            String name="Test "+number;
            String key="test_"+number;
            LinearLayout row=new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(spacing,0,spacing,0);
            row.setBackground(shape(0xff131217,spacing));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,0,1);
            params.bottomMargin=i==4 ? 0 : spacing;
            panel.addView(row,params);
            row.addView(text(name,spacing*1.65f),new LinearLayout.LayoutParams(0,-2,1));
            Switch toggle=new TestSwitch();
            toggle.setContentDescription(name);
            android.content.SharedPreferences prefs=activity.getSharedPreferences("test_menu",0);
            toggle.setChecked(prefs.getBoolean(key,false));
            toggle.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean(key,checked).apply());
            row.addView(toggle, new LinearLayout.LayoutParams(spacing*6, spacing*4));
            row.setOnClickListener(v->toggle.toggle());
        }
    }

    private void renderWorldEdit() {
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(spacing,0,spacing,0);
        header.setBackground(shape(0xff131217,spacing));
        panel.addView(header,new LinearLayout.LayoutParams(-1,0,1));
        header.addView(text("WorldEdit",spacing*1.65f),new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle = new TestSwitch();
        toggle.setContentDescription("WorldEdit");
        toggle.setChecked(WorldEdit.active());
        header.addView(toggle,new LinearLayout.LayoutParams(spacing*6,spacing*4));
        toggle.setOnCheckedChangeListener((button,checked) -> {
            if (checked) {
                boolean ready;
                try { ready = WorldEdit.start(activity); }
                catch (LinkageError error) { ready = false; }
                if (!ready) android.widget.Toast.makeText(activity,"Unable to hook this Minecraft build.",0).show();
            } else WorldEdit.stop();
            InbuiltOverlayManager manager = InbuiltOverlayManager.getInstance();
            if (manager != null) manager.showEnabledOverlays();
            render();
        });
        header.setOnClickListener(v -> toggle.toggle());
        TextView status = text("",spacing);
        panel.addView(status,new LinearLayout.LayoutParams(-1,0,1));
        status.post(new Runnable() {
            @Override public void run() {
                if (!status.isAttachedToWindow()) return;
                status.setText(WorldEdit.active() ? WorldEdit.status() : "Select two points with a wooden axe.");
                status.postDelayed(this,500);
            }
        });
        String[] actions = {"Fill with held block", "Delete selection", "Undo"};
        for(int i=0; i<actions.length; i++) {
            final int action=i+1;
            TextView control=text(actions[i],spacing*1.25f);
            control.setPadding(spacing,0,spacing,0);
            control.setBackground(shape(0xff131217,spacing));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,0,1);
            params.topMargin=spacing;
            panel.addView(control,params);
            control.setEnabled(WorldEdit.active());
            control.setAlpha(WorldEdit.active()?1f:.55f);
            control.setOnClickListener(v -> WorldEdit.action(action));
        }
    }

    private final class TestSwitch extends Switch {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TestSwitch() {
            super(activity);
        }

        @Override protected void onDraw(Canvas canvas) {
            float height = getHeight() * .82f;
            float radius = height / 2;
            float top = (getHeight() - height) / 2;
            float inset = Math.max(1f, spacing * .12f);
            paint.setColor(isChecked() ? 0xffbcb4d9 : 0xff9895a4);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(inset * 2);
            canvas.drawRoundRect(inset, top + inset, getWidth() - inset,
                    top + height - inset, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
            float center = isChecked() ? getWidth() - radius : radius;
            canvas.drawCircle(center, getHeight() / 2f, radius * .50f, paint);
        }
    }

    public boolean isShowing() { return dialog != null && dialog.isShowing(); }
    public void hide() { if (isShowing()) dialog.dismiss(); }
}
