package git.artdeell.mojo.fragments;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceVideoFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceControlFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceJavaFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceMiscellaneousFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceExperimentalFragment;

/** RW Launcher settings shell with persistent left-side category navigation. */
public class RWSettingsFragment extends Fragment implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {
    public static final String TAG = "RWSettingsFragment";

    private LinearLayout navigation;
    private int selectedIndex = 0;
    private final String[] labels = {"General", "Video", "Controls", "Java", "Miscellaneous", "Experimental"};
    private final Class<?>[] screens = {
            LauncherPreferenceFragment.class,
            LauncherPreferenceVideoFragment.class,
            LauncherPreferenceControlFragment.class,
            LauncherPreferenceJavaFragment.class,
            LauncherPreferenceMiscellaneousFragment.class,
            LauncherPreferenceExperimentalFragment.class
    };

    public RWSettingsFragment() {
        super(R.layout.fragment_rw_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        navigation = view.findViewById(R.id.rw_settings_nav);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView item = new TextView(requireContext());
            item.setText(labels[i]);
            item.setTextSize(13);
            item.setTextColor(Color.WHITE);
            item.setTypeface(null, Typeface.BOLD);
            item.setGravity(android.view.Gravity.CENTER_VERTICAL);
            item.setPadding(dp(12), 0, dp(8), 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            params.bottomMargin = dp(5);
            navigation.addView(item, params);
            item.setOnClickListener(v -> showScreen(index));
        }
        if (state == null) showScreen(0);
        else updateNavigation();
    }

    private void showScreen(int index) {
        selectedIndex = index;
        updateNavigation();
        Fragment fragment;
        try {
            fragment = (Fragment) screens[index].getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new IllegalStateException("Could not open settings category " + labels[index], e);
        }
        getChildFragmentManager().beginTransaction()
                .replace(R.id.rw_settings_content, fragment, "rw_settings_" + index)
                .commit();
    }

    private void updateNavigation() {
        if (navigation == null) return;
        for (int i = 0; i < navigation.getChildCount(); i++) {
            View item = navigation.getChildAt(i);
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dp(8));
            background.setColor(i == selectedIndex ? Color.rgb(55, 29, 79) : Color.TRANSPARENT);
            item.setBackground(background);
            item.setAlpha(i == selectedIndex ? 1f : 0.78f);
        }
    }

    @Override
    public boolean onPreferenceStartFragment(@NonNull PreferenceFragmentCompat caller, @NonNull Preference preference) {
        String fragmentName = preference.getFragment();
        if (fragmentName == null) return false;
        Fragment fragment = getChildFragmentManager().getFragmentFactory()
                .instantiate(requireContext().getClassLoader(), fragmentName);
        fragment.setArguments(preference.getExtras());
        getChildFragmentManager().beginTransaction()
                .replace(R.id.rw_settings_content, fragment, fragmentName)
                .addToBackStack(fragmentName)
                .commit();
        return true;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
