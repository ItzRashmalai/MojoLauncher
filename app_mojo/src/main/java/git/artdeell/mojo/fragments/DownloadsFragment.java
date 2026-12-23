package git.artdeell.mojo.fragments;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.modding.modpacks.api.ApiHandler;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.profiles.VersionSelectorDialog;

import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** RW Launcher's standalone content browser for mods, resource packs and shaders. */
public class DownloadsFragment extends Fragment {
    public static final String TAG = "DownloadsFragment";
    private static final String MODRINTH = "Modrinth";
    private static final String CURSEFORGE = "CurseForge";

    private Spinner categorySpinner;
    private Spinner platformSpinner;
    private EditText searchInput;
    private TextView versionLabel;
    private LinearLayout resultsContainer;
    private Button searchButton;
    private String selectedMinecraftVersion = "";

    private static final String[] CATEGORIES = {"Mods", "Resource Packs", "Shaders"};
    private static final String[] PLATFORMS = {MODRINTH, CURSEFORGE};

    public DownloadsFragment() { super(); }

    @Nullable
    @Override
    public View onCreateView(@NonNull android.view.LayoutInflater inflater,
                             @Nullable ViewGroup container, @Nullable Bundle state) {
        Context context = requireContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(12));
        root.setBackgroundColor(Color.rgb(16, 13, 22));

        TextView title = text("Downloads", 25, Color.WHITE, true);
        root.addView(title);
        TextView subtitle = text("Browse Minecraft content from Modrinth or CurseForge", 12,
                Color.rgb(199, 184, 213), false);
        root.addView(subtitle, params(-1, -2, 0, 0, 0, dp(12)));

        LinearLayout selectors = new LinearLayout(context);
        selectors.setOrientation(LinearLayout.HORIZONTAL);
        categorySpinner = spinner(CATEGORIES);
        platformSpinner = spinner(PLATFORMS);
        selectors.addView(categorySpinner, new LinearLayout.LayoutParams(0, dp(46), 1));
        selectors.addView(platformSpinner, new LinearLayout.LayoutParams(0, dp(46), 1));
        root.addView(selectors);

        LinearLayout versionRow = new LinearLayout(context);
        versionRow.setGravity(Gravity.CENTER_VERTICAL);
        versionLabel = text("Minecraft version: Any", 13, Color.WHITE, false);
        versionRow.addView(versionLabel, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button versionButton = button("Choose version");
        versionRow.addView(versionButton, new LinearLayout.LayoutParams(-2, dp(42)));
        root.addView(versionRow, params(-1, -2, 0, dp(4), 0, dp(4)));
        versionButton.setOnClickListener(v -> VersionSelectorDialog.open(requireContext(), true,
                (id, snapshot) -> {
                    selectedMinecraftVersion = id == null ? "" : id;
                    versionLabel.setText("Minecraft version: " +
                            (selectedMinecraftVersion.isEmpty() ? "Any" : selectedMinecraftVersion));
                }));

        LinearLayout searchRow = new LinearLayout(context);
        searchInput = new EditText(context);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setHintTextColor(Color.rgb(160, 145, 174));
        searchInput.setHint("Search content...");
        searchInput.setBackgroundColor(Color.rgb(42, 32, 53));
        searchInput.setPadding(dp(10), 0, dp(10), 0);
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, dp(46), 1));
        searchButton = button("Search");
        searchRow.addView(searchButton, new LinearLayout.LayoutParams(dp(92), dp(46)));
        root.addView(searchRow, params(-1, -2, 0, 0, 0, dp(10)));

        ScrollView scroll = new ScrollView(context);
        resultsContainer = new LinearLayout(context);
        resultsContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(resultsContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        searchButton.setOnClickListener(v -> searchContent());
        categorySpinner.setOnItemSelectedListener(new SimpleSelectionListener(() -> searchContent()));
        platformSpinner.setOnItemSelectedListener(new SimpleSelectionListener(() -> searchContent()));
        showMessage("Choose a category and platform, then search.");
        return root;
    }

    private void searchContent() {
        if (searchButton == null || !isAdded()) return;
        searchButton.setEnabled(false);
        showMessage("Searching...");
        final String category = (String) categorySpinner.getSelectedItem();
        final String platform = (String) platformSpinner.getSelectedItem();
        final String query = searchInput.getText().toString().trim();
        final String mcVersion = selectedMinecraftVersion;
        MojoApplication.sExecutorService.execute(() -> {
            try {
                ArrayList<Project> projects = MODRINTH.equals(platform)
                        ? searchModrinth(category, query, mcVersion)
                        : searchCurseForge(category, query, mcVersion);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    searchButton.setEnabled(true);
                    displayProjects(projects);
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    searchButton.setEnabled(true);
                    showMessage("Search failed: " + e.getMessage());
                });
            }
        });
    }

    private ArrayList<Project> searchModrinth(String category, String query, String version) throws Exception {
        String type = "Mods".equals(category) ? "mod" :
                ("Resource Packs".equals(category) ? "resourcepack" : "shader");
        String facets = "[[\"project_type:" + type + "\"]" +
                (version.isEmpty() ? "" : ",[\"versions:" + version + "\"]") + "]";
        String url = "https://api.modrinth.com/v2/search?query=" + enc(query) +
                "&facets=" + enc(facets) + "&limit=30&index=relevance";
        JsonObject response = ApiHandler.getFullUrl(url, JsonObject.class);
        if (response == null || !response.has("hits")) throw new Exception("Modrinth did not return results");
        ArrayList<Project> result = new ArrayList<>();
        JsonArray hits = response.getAsJsonArray("hits");
        for (JsonElement element : hits) {
            JsonObject hit = element.getAsJsonObject();
            result.add(new Project(MODRINTH,
                    hit.get("project_id").getAsString(),
                    safe(hit, "title", "Untitled"),
                    safe(hit, "description", ""),
                    safe(hit, "icon_url", "")));
        }
        return result;
    }

    private ArrayList<Project> searchCurseForge(String category, String query, String version) throws Exception {
        String key = getString(R.string.curseforge_api_key);
        if (key == null || key.trim().isEmpty() || "DUMMY".equals(key.trim()))
            throw new Exception("CurseForge needs an API key configured in this build.");
        int classId = "Mods".equals(category) ? 6 :
                ("Resource Packs".equals(category) ? 12 : 6552);
        String url = "https://api.curseforge.com/v1/mods/search?gameId=432&classId=" + classId +
                "&searchFilter=" + enc(query) + "&sortField=1&sortOrder=desc&pageSize=30" +
                (version.isEmpty() ? "" : "&gameVersion=" + enc(version));
        Map<String, String> headers = new HashMap<>();
        headers.put("x-api-key", key);
        JsonObject response = ApiHandler.getFullUrl(headers, url, JsonObject.class);
        if (response == null || !response.has("data")) throw new Exception("CurseForge did not return results");
        ArrayList<Project> result = new ArrayList<>();
        for (JsonElement element : response.getAsJsonArray("data")) {
            JsonObject hit = element.getAsJsonObject();
            JsonElement logo = hit.get("logo");
            String icon = "";
            if (logo != null && logo.isJsonObject()) icon = safe(logo.getAsJsonObject(), "thumbnailUrl", "");
            result.add(new Project(CURSEFORGE, hit.get("id").getAsString(),
                    safe(hit, "name", "Untitled"), safe(hit, "summary", ""), icon));
        }
        return result;
    }

    private void displayProjects(ArrayList<Project> projects) {
        resultsContainer.removeAllViews();
        if (projects == null || projects.isEmpty()) {
            showMessage("No results found. Try another search or Minecraft version.");
            return;
        }
        TextView count = text(projects.size() + " RESULTS", 11,
                Color.rgb(190, 175, 205), true);
        count.setPadding(dp(4), dp(8), dp(4), dp(8));
        resultsContainer.addView(count);

        for (Project project : projects) {
            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            android.graphics.drawable.GradientDrawable cardBackground =
                    new android.graphics.drawable.GradientDrawable();
            cardBackground.setColor(Color.rgb(34, 26, 45));
            cardBackground.setCornerRadius(dp(12));
            cardBackground.setStroke(dp(1), Color.rgb(67, 48, 87));
            card.setBackground(cardBackground);

            TextView name = text(project.title, 16, Color.WHITE, true);
            card.addView(name);

            TextView description = text(project.description == null || project.description.trim().isEmpty()
                    ? "No description provided." : project.description, 12,
                    Color.rgb(190, 180, 202), false);
            description.setMaxLines(2);
            description.setPadding(0, dp(5), 0, dp(8));
            card.addView(description);

            LinearLayout footer = new LinearLayout(requireContext());
            footer.setGravity(Gravity.CENTER_VERTICAL);
            TextView source = text(project.platform.toUpperCase(), 10,
                    Color.rgb(190, 160, 230), true);
            footer.addView(source, new LinearLayout.LayoutParams(0, dp(38), 1));

            Button filesButton = button("VIEW FILES");
            filesButton.setTextSize(11);
            footer.addView(filesButton, new LinearLayout.LayoutParams(dp(118), dp(38)));
            card.addView(footer);

            LinearLayout.LayoutParams cardParams = params(-1, -2, 0, 0, 0, dp(10));
            resultsContainer.addView(card, cardParams);
            View.OnClickListener openFiles = v -> loadProjectFiles(project);
            card.setOnClickListener(openFiles);
            filesButton.setOnClickListener(openFiles);
        }
    }

    private void loadProjectFiles(Project project) {
        showMessage("Loading versions for " + project.title + "...");
        MojoApplication.sExecutorService.execute(() -> {
            try {
                ArrayList<DownloadFile> files = MODRINTH.equals(project.platform)
                        ? getModrinthFiles(project) : getCurseForgeFiles(project);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    if (files.isEmpty()) {
                        new AlertDialog.Builder(requireContext()).setMessage(
                                "No downloadable files were returned for this project.").setPositiveButton("OK", null).show();
                        return;
                    }
                    String[] labels = new String[files.size()];
                    for (int i = 0; i < files.size(); i++) labels[i] = files.get(i).label;
                    new AlertDialog.Builder(requireContext()).setTitle("Choose a version")
                            .setItems(labels, (dialog, which) -> downloadFile(project, files.get(which)))
                            .setNegativeButton("Cancel", null).show();
                    displayProjects(new ArrayList<Project>());
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (isAdded()) showMessage("Could not load files: " + e.getMessage());
                });
            }
        });
    }

    private ArrayList<DownloadFile> getModrinthFiles(Project project) throws Exception {
        String url = "https://api.modrinth.com/v2/project/" + enc(project.id) + "/version";
        if (!selectedMinecraftVersion.isEmpty())
            url += "?game_versions=" + enc("[\"" + selectedMinecraftVersion + "\"]");
        JsonArray versions = ApiHandler.getFullUrl(url, JsonArray.class);
        if (versions == null) throw new Exception("No version data");
        ArrayList<DownloadFile> files = new ArrayList<>();
        for (JsonElement element : versions) {
            JsonObject version = element.getAsJsonObject();
            JsonArray versionFiles = version.getAsJsonArray("files");
            if (versionFiles == null || versionFiles.size() == 0) continue;
            JsonObject chosen = versionFiles.get(0).getAsJsonObject();
            for (JsonElement fileElement : versionFiles) {
                JsonObject candidate = fileElement.getAsJsonObject();
                if (candidate.has("primary") && candidate.get("primary").getAsBoolean()) {
                    chosen = candidate;
                    break;
                }
            }
            String downloadUrl = safe(chosen, "url", "");
            String filename = safe(chosen, "filename", "download.jar");
            if (!downloadUrl.isEmpty()) files.add(new DownloadFile(
                    safe(version, "name", safe(version, "version_number", "Latest")) + " • " +
                            safe(version, "version_number", ""),
                    filename, downloadUrl));
        }
        return files;
    }

    private ArrayList<DownloadFile> getCurseForgeFiles(Project project) throws Exception {
        String key = getString(R.string.curseforge_api_key);
        Map<String, String> headers = new HashMap<>();
        headers.put("x-api-key", key);
        String url = "https://api.curseforge.com/v1/mods/" + project.id +
                "/files?pageSize=50" + (selectedMinecraftVersion.isEmpty() ? "" :
                "&gameVersion=" + enc(selectedMinecraftVersion));
        JsonObject response = ApiHandler.getFullUrl(headers, url, JsonObject.class);
        if (response == null || !response.has("data")) throw new Exception("No file data from CurseForge");
        ArrayList<DownloadFile> files = new ArrayList<>();
        for (JsonElement element : response.getAsJsonArray("data")) {
            JsonObject file = element.getAsJsonObject();
            String downloadUrl = safe(file, "downloadUrl", "");
            if (downloadUrl.isEmpty()) continue;
            files.add(new DownloadFile(safe(file, "displayName", safe(file, "fileName", "File")),
                    safe(file, "fileName", "download.jar"), downloadUrl));
        }
        return files;
    }

    private void downloadFile(Project project, DownloadFile file) {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(requireContext(), "Select a Minecraft instance first.", Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        String folder = "Mods".equals((String) categorySpinner.getSelectedItem()) ? "mods" :
                ("Resource Packs".equals((String) categorySpinner.getSelectedItem()) ? "resourcepacks" : "shaderpacks");
        File destinationDirectory = new File(gameDirectory, folder);
        if (!FileUtils.ensureDirectorySilently(destinationDirectory)) {
            Toast.makeText(requireContext(), "Could not create " + folder + " folder.", Toast.LENGTH_LONG).show();
            return;
        }
        String safeName = new File(file.filename).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
        File destination = new File(destinationDirectory, safeName);
        try {
            if (!destination.getCanonicalPath().startsWith(destinationDirectory.getCanonicalPath() + File.separator))
                throw new Exception("Invalid file name");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Invalid download filename.", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(requireContext(), "Downloading " + file.filename + "...", Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.execute(() -> {
            File temporary = new File(destinationDirectory, safeName + ".part");
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(file.url).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(true);
                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(temporary)) {
                    byte[] buffer = new byte[16384];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    output.flush();
                } finally {
                    connection.disconnect();
                }
                if (destination.exists() && !destination.delete()) throw new Exception("Could not replace existing file");
                if (!temporary.renameTo(destination)) throw new Exception("Could not save downloaded file");
                Tools.runOnUiThread(() -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Downloaded to " + folder + "/", Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                temporary.delete();
                Tools.runOnUiThread(() -> {
                    if (isAdded()) Toast.makeText(requireContext(), "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showMessage(String message) {
        if (resultsContainer == null) return;
        resultsContainer.removeAllViews();
        TextView view = text(message, 14, Color.rgb(199, 184, 213), false);
        view.setPadding(dp(12), dp(16), dp(12), dp(16));
        resultsContainer.addView(view);
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(requireContext());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, values);
        spinner.setAdapter(adapter);
        spinner.setBackgroundColor(Color.rgb(42, 32, 53));
        return spinner;
    }

    private Button button(String label) {
        Button button = new Button(requireContext());
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(50, 20, 92)));
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        return text;
    }

    private LinearLayout.LayoutParams params(int width, int height, float weight,
                                              int left, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height, weight);
        p.setMargins(left, top, 0, bottom);
        return p;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static String enc(String value) throws Exception {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
    }

    private static String safe(JsonObject object, String key, String fallback) {
        JsonElement value = object == null ? null : object.get(key);
        return value == null || value.isJsonNull() ? fallback : value.getAsString();
    }

    private static class Project {
        final String platform, id, title, description, icon;
        Project(String platform, String id, String title, String description, String icon) {
            this.platform = platform; this.id = id; this.title = title;
            this.description = description; this.icon = icon;
        }
    }

    private static class DownloadFile {
        final String label, filename, url;
        DownloadFile(String label, String filename, String url) {
            this.label = label; this.filename = filename; this.url = url;
        }
    }

    private static class SimpleSelectionListener implements android.widget.AdapterView.OnItemSelectedListener {
        private final Runnable action;
        private boolean initial = true;
        SimpleSelectionListener(Runnable action) { this.action = action; }
        @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
            if (initial) { initial = false; return; }
            action.run();
        }
        @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
    }
}
