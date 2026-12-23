package git.artdeell.mojo.utils.profiles;

import static git.artdeell.mojo.extra.ExtraCore.getValue;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.R;
import git.artdeell.mojo.extra.ExtraConstants;

public class VersionSelectorDialog {
    private static final int PURPLE = Color.rgb(50, 20, 92);
    private static final int MUTED = Color.rgb(190, 175, 205);

    public static void open(Context context, boolean hideCustomVersions, VersionSelectorListener listener) {
        JVersionList list = (JVersionList) getValue(ExtraConstants.RELEASE_TABLE);
        JVersionList.Version[] versions = list == null || list.versions == null
                ? new JVersionList.Version[0] : list.versions;
        VersionListAdapter data = new VersionListAdapter(versions, hideCustomVersions, context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(16, 13, 22));
        int width = (int) (context.getResources().getDisplayMetrics().widthPixels * 0.82f);
        int height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.78f);

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setBackgroundColor(Color.rgb(27, 20, 38));
        root.addView(left, new LinearLayout.LayoutParams((int)(width * 0.30f), height));

        TextView heading = new TextView(context);
        heading.setText("VERSIONS");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(14);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setPadding(dp(context, 14), dp(context, 18), dp(context, 8), dp(context, 14));
        left.addView(heading);

        ListView categories = new ListView(context);
        categories.setDivider(null);
        categories.setSelector(android.R.color.transparent);
        left.addView(categories, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout right = new LinearLayout(context);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 8));
        root.addView(right, new LinearLayout.LayoutParams(0, height, 1));

        TextView selectedCategory = new TextView(context);
        selectedCategory.setTextColor(Color.WHITE);
        selectedCategory.setTextSize(18);
        selectedCategory.setTypeface(null, Typeface.BOLD);
        selectedCategory.setPadding(dp(context, 8), dp(context, 6), dp(context, 8), dp(context, 12));
        right.addView(selectedCategory);

        ListView versionRows = new ListView(context);
        versionRows.setDividerHeight(dp(context, 1));
        right.addView(versionRows, new LinearLayout.LayoutParams(-1, 0, 1));

        AlertDialog dialog = new AlertDialog.Builder(context).setView(root).create();
        final int[] selectedGroup = {0};

        BaseAdapter categoryAdapter = new BaseAdapter() {
            @Override public int getCount() { return data.getGroupCount(); }
            @Override public Object getItem(int position) { return data.getGroupName(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row = convertView instanceof TextView ? (TextView) convertView : new TextView(context);
                row.setText(data.getGroupName(position));
                row.setTextSize(12);
                row.setTypeface(null, Typeface.BOLD);
                row.setTextColor(position == selectedGroup[0] ? Color.WHITE : MUTED);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(context, 12), 0, dp(context, 6), 0);
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(dp(context, 8));
                bg.setColor(position == selectedGroup[0] ? PURPLE : Color.TRANSPARENT);
                row.setBackground(bg);
                row.setMinHeight(dp(context, 46));
                return row;
            }
        };
        BaseAdapter versionsAdapter = new BaseAdapter() {
            @Override public int getCount() { return data.getChildrenCount(selectedGroup[0]); }
            @Override public Object getItem(int position) { return data.getChild(selectedGroup[0], position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row = convertView instanceof TextView ? (TextView) convertView : new TextView(context);
                row.setText(data.getChild(selectedGroup[0], position));
                row.setTextColor(Color.WHITE);
                row.setTextSize(14);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(context, 14), 0, dp(context, 8), 0);
                row.setMinHeight(dp(context, 48));
                return row;
            }
        };
        categories.setAdapter(categoryAdapter);
        versionRows.setAdapter(versionsAdapter);
        selectedCategory.setText(data.getGroupName(0));
        categories.setOnItemClickListener((parent, view, position, id) -> {
            selectedGroup[0] = position;
            selectedCategory.setText(data.getGroupName(position));
            categoryAdapter.notifyDataSetChanged();
            versionsAdapter.notifyDataSetChanged();
            versionRows.setSelection(0);
        });
        versionRows.setOnItemClickListener((parent, view, position, id) -> {
            listener.onVersionSelected(data.getChild(selectedGroup[0], position),
                    data.isSnapshotSelected(selectedGroup[0]));
            dialog.dismiss();
        });
        dialog.show();
        dialog.getWindow().setLayout(width, height);
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
