package top.niunaijun.blackbox.utils.compat;

import android.app.ActivityManager;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.utils.DrawableUtils;

public class TaskDescriptionCompat {
    public static ActivityManager.TaskDescription fix(ActivityManager.TaskDescription description) {
        if (description == null) {
            return null;
        }
        try {
            CharSequence applicationLabel = getApplicationLabel();
            String label = getTaskDescriptionLabel(
                    BlackBoxCore.getUserId(),
                    applicationLabel != null ? applicationLabel : description.getLabel());
            Bitmap icon = description.getIcon();
            if (icon == null) {
                Drawable drawable = getApplicationIcon();
                if (drawable != null) {
                    icon = DrawableUtils.drawableToBitmap(drawable, 96, 96);
                }
            }
            return new ActivityManager.TaskDescription(label, icon, description.getPrimaryColor());
        } catch (Throwable ignored) {
            return description;
        }
    }

    public static String getTaskDescriptionLabel(int userId, CharSequence label) {
        String taskLabel = BlackBoxCore.getTaskDescriptionLabel();
        if (taskLabel != null && !taskLabel.trim().isEmpty()) {
            return taskLabel;
        }
        CharSequence applicationLabel = getApplicationLabel();
        CharSequence fallbackLabel = applicationLabel != null ? applicationLabel : label;
        return "[B" + userId + "]" + (fallbackLabel == null ? "Application" : fallbackLabel);
    }

    private static CharSequence getApplicationLabel() {
        try {
            PackageManager pm = BlackBoxCore.getPackageManager();
            return pm.getApplicationLabel(
                    pm.getApplicationInfo(BlackBoxCore.getAppPackageName(), 0));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Drawable getApplicationIcon() {
        try {
            PackageManager pm = BlackBoxCore.getPackageManager();
            return pm.getApplicationIcon(BlackBoxCore.getAppPackageName());
        } catch (Exception ignored) {
            return null;
        }
    }
}
