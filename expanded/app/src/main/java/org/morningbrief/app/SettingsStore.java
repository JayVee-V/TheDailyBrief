package org.morningbrief.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class SettingsStore {
    private static final String PREFS = "morning_brief";
    private static final String K_LOCATION = "location";
    private static final String K_SOURCES = "sources";
    private static final String K_SETUP = "setup_complete";
    private static final String K_LAST_REFRESH = "last_refresh";
    private static final String K_SPORTS = "include_sports";
    private static final String K_OBITS = "include_obits";
    private static final String K_OPINION = "include_opinion";
    private static final String K_RECIPES = "include_recipes";
    private static final String K_THEME = "appearance_theme";

    private SettingsStore() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isSetup(Context c) { return prefs(c).getBoolean(K_SETUP, false); }
    static void setSetup(Context c, boolean ready) { prefs(c).edit().putBoolean(K_SETUP, ready).apply(); }

    static String theme(Context c) {
        String value = prefs(c).getString(K_THEME, "system");
        if (!"light".equals(value) && !"dark".equals(value)) return "system";
        return value;
    }

    static void saveTheme(Context c, String value) {
        if (!"light".equals(value) && !"dark".equals(value)) value = "system";
        prefs(c).edit().putString(K_THEME, value).apply();
    }

    static boolean useDark(Context c) {
        String value = theme(c);
        if ("dark".equals(value)) return true;
        if ("light".equals(value)) return false;
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    static int themeIndex(Context c) {
        String value = theme(c);
        if ("light".equals(value)) return 1;
        if ("dark".equals(value)) return 2;
        return 0;
    }

    static LocationInfo getLocation(Context c) {
        return decodeLocation(prefs(c).getString(K_LOCATION, ""));
    }

    private static LocationInfo decodeLocation(String raw) {
        LocationInfo out = new LocationInfo();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject o = new JSONObject(raw);
            out.zip = o.optString("zip", "");
            out.city = o.optString("city", "");
            out.state = o.optString("state", "");
            out.county = o.optString("county", "");
            out.timezone = o.optString("timezone", "America/Detroit");
            out.latitude = o.optDouble("latitude", 0);
            out.longitude = o.optDouble("longitude", 0);
        } catch (Exception ignored) {}
        return out;
    }

    private static JSONObject encodeLocation(LocationInfo loc) throws org.json.JSONException {
        JSONObject o = new JSONObject();
        o.put("zip", loc.zip);
        o.put("city", loc.city);
        o.put("state", loc.state);
        o.put("county", loc.county);
        o.put("timezone", loc.timezone);
        o.put("latitude", loc.latitude);
        o.put("longitude", loc.longitude);
        return o;
    }

    static List<SourceConfig> getSources(Context c) {
        return decodeSources(prefs(c).getString(K_SOURCES, "[]"));
    }

    private static List<SourceConfig> decodeSources(String raw) {
        List<SourceConfig> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                SourceConfig s = new SourceConfig();
                s.name = o.optString("name", "Source");
                s.feedUrl = o.optString("feedUrl", "");
                s.homepageUrl = o.optString("homepageUrl", "");
                s.mode = o.optString("mode", "direct");
                s.enabled = o.optBoolean("enabled", true);
                s.failures = o.optInt("failures", 0);
                if (!s.feedUrl.trim().isEmpty()) out.add(s);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static JSONArray encodeSources(List<SourceConfig> sources) throws org.json.JSONException {
        JSONArray a = new JSONArray();
        for (SourceConfig s : sources) {
            JSONObject o = new JSONObject();
            o.put("name", s.name);
            o.put("feedUrl", s.feedUrl);
            o.put("homepageUrl", s.homepageUrl);
            o.put("mode", s.mode);
            o.put("enabled", s.enabled);
            o.put("failures", s.failures);
            a.put(o);
        }
        return a;
    }

    static boolean includeSports(Context c) { return prefs(c).getBoolean(K_SPORTS, false); }
    static boolean includeObits(Context c) { return prefs(c).getBoolean(K_OBITS, false); }
    static boolean includeOpinion(Context c) { return prefs(c).getBoolean(K_OPINION, false); }
    static boolean includeRecipes(Context c) { return prefs(c).getBoolean(K_RECIPES, false); }

    static synchronized void saveLocalSettings(Context c, LocationInfo location, List<SourceConfig> sources,
                                               boolean sports, boolean obits, boolean opinion, boolean recipes)
            throws org.json.JSONException {
        prefs(c).edit().putString(K_LOCATION, encodeLocation(location).toString())
            .putString(K_SOURCES, encodeSources(sources).toString())
            .putBoolean(K_SPORTS, sports).putBoolean(K_OBITS, obits)
            .putBoolean(K_OPINION, opinion).putBoolean(K_RECIPES, recipes).apply();
    }

    static final class LocalSettings {
        final LocationInfo location;
        final List<SourceConfig> sources;
        final boolean sports, obits, opinion, recipes;
        final String key;

        LocalSettings(Context c) {
            location = getLocation(c);
            sources = getSources(c);
            sports = includeSports(c);
            obits = includeObits(c);
            opinion = includeOpinion(c);
            recipes = includeRecipes(c);
            JSONArray enabled = new JSONArray();
            for (SourceConfig source : sources) {
                if (source.enabled) {
                    enabled.put(new JSONArray().put(source.name).put(source.feedUrl)
                        .put(source.homepageUrl).put(source.mode));
                }
            }
            key = new JSONArray().put(location.zip).put(Double.toString(location.latitude)).put(Double.toString(location.longitude))
                .put(enabled).put(sports).put(obits).put(opinion).put(recipes).toString();
        }
    }

    static synchronized LocalSettings localSettings(Context c) {
        return new LocalSettings(c);
    }

    static List<SourceConfig> fetchSources(Context c, LocalSettings settings) {
        SharedPreferences p = prefs(c);
        if (settings.key.equals(p.getString("local_feed_settings", ""))) {
            return decodeSources(p.getString("local_feed_state", "[]"));
        }
        return FeedDiscovery.mergePreferredSources(settings.location, settings.sources);
    }

    static synchronized void saveFeedState(Context c, LocalSettings settings, List<SourceConfig> sources)
            throws org.json.JSONException {
        if (settings.key.equals(localSettings(c).key)) {
            prefs(c).edit().putString("local_feed_settings", settings.key)
                .putString("local_feed_state", encodeSources(sources).toString()).apply();
        }
    }

    static long lastRefresh(Context c) {
        return readLocalEdition(c).timestamp;
    }

    static final class LocalEdition {
        final LocationInfo location;
        final List<Story> stories;
        final WeatherData weather;
        final boolean weatherFresh;
        final long timestamp;
        final String settingsKey;
        final String legacyHtml;

        LocalEdition(LocationInfo location, List<Story> stories, WeatherData weather,
                     boolean weatherFresh, long timestamp, String settingsKey, String legacyHtml) {
            this.location = location;
            this.stories = stories;
            this.weather = weather;
            this.weatherFresh = weatherFresh;
            this.timestamp = timestamp;
            this.settingsKey = settingsKey;
            this.legacyHtml = legacyHtml;
        }
    }

    static AtomicFile localEditionFile(Context c) {
        return new AtomicFile(new File(c.getFilesDir(), "local-edition.json"));
    }

    static synchronized LocalEdition readLocalEdition(Context c) {
        try {
            JSONObject root = new JSONObject(new String(localEditionFile(c).readFully(), StandardCharsets.UTF_8));
            return new LocalEdition(decodeLocation(root.getJSONObject("location").toString()),
                decodeStories(root.getJSONArray("stories")), decodeWeather(root.getJSONObject("weather")),
                root.getBoolean("weatherFresh"), root.getLong("timestamp"), root.getString("settingsKey"), "");
        } catch (Exception e) {
            // The old cache remains readable until the first successful snapshot write.
            String html = readLegacyEdition(c);
            List<Story> stories = decodeStories(prefs(c).getString("story_cache", "[]"));
            if (!stories.isEmpty() && html.contains("<!--news:")
                    && !html.contains("<!--news:" + SavedNews.marker(stories.get(0).url) + "-->")) {
                stories.clear();
            }
            if (!html.contains("class='lead-copy'")) stories.clear();
            return new LocalEdition(getLocation(c), stories, loadLegacyWeather(c),
                !html.contains(" · CACHED"), prefs(c).getLong(K_LAST_REFRESH, 0L), "", html);
        }
    }

    static synchronized void saveLocalEdition(Context c, LocalEdition edition) throws Exception {
        if (!edition.settingsKey.equals(localSettings(c).key)) {
            throw new IllegalStateException("Local settings changed during refresh. Update the edition again.");
        }
        JSONObject root = new JSONObject().put("location", encodeLocation(edition.location))
            .put("stories", encodeStories(edition.stories)).put("weather", encodeWeather(edition.weather))
            .put("weatherFresh", edition.weatherFresh).put("timestamp", edition.timestamp)
            .put("settingsKey", edition.settingsKey);
        AtomicFile file = localEditionFile(c);
        FileOutputStream output = file.startWrite();
        try {
            output.write(root.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(output);
        } catch (Exception e) {
            file.failWrite(output);
            throw e;
        }
    }

    private static String readLegacyEdition(Context c) {
        try {
            File f = new File(c.getFilesDir(), "morning-brief.html");
            if (!f.exists()) return "";
            try (FileInputStream in = new FileInputStream(f); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) >= 0) { if (n > 0) out.write(buf, 0, n); }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return "";
        }
    }

    private static JSONArray encodeStories(List<Story> stories) throws org.json.JSONException {
        JSONArray a = new JSONArray();
        for (Story st : stories) {
            JSONObject o = new JSONObject();
            o.put("source", st.source);
            o.put("sourceMode", st.sourceMode);
            o.put("title", st.title);
            o.put("url", st.url);
            o.put("summary", st.summary);
            o.put("imageUrl", st.imageUrl);
            o.put("publishedEpoch", st.publishedEpoch);
            o.put("editorialScore", st.editorialScore);
            o.put("topic", st.topic);
            o.put("section", st.section);
            a.put(o);
        }
        return a;
    }

    private static List<Story> decodeStories(String raw) {
        try { return decodeStories(new JSONArray(raw)); }
        catch (org.json.JSONException e) { return new ArrayList<>(); }
    }

    private static List<Story> decodeStories(JSONArray a) {
        List<Story> out = new ArrayList<>();
        try {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Story st = new Story();
                st.source = o.optString("source", "");
                st.sourceMode = o.optString("sourceMode", "");
                st.title = o.optString("title", "");
                st.url = o.optString("url", "");
                st.summary = o.optString("summary", "");
                st.imageUrl = o.optString("imageUrl", "");
                st.publishedEpoch = o.optLong("publishedEpoch", 0L);
                st.editorialScore = o.optDouble("editorialScore", 0);
                st.topic = o.optString("topic", "general");
                st.section = o.optString("section", "MORE TO KNOW");
                st.cached = true;
                if (!st.title.trim().isEmpty() && !st.url.trim().isEmpty()) out.add(st);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static File storyHistoryFile(Context c) {
        return new File(c.getFilesDir(), "story_history.txt");
    }

    static Set<String> loadShownStoryKeys(Context c) {
        Set<String> out = new HashSet<>();
        File f = storyHistoryFile(c);
        if (!f.exists()) return out;
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (n > 0) bytes.write(buf, 0, n);
            }
            String raw = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            for (String line : raw.split("\\r?\\n")) {
                String key = line.trim();
                if (!key.isEmpty()) out.add(key);
            }
        } catch (Exception ignored) {}
        return out;
    }

    static boolean wasStoryShown(Set<String> shown, Story story) {
        String urlKey = storyUrlKey(story == null ? "" : story.url);
        String titleKey = storyTitleKey(story == null ? "" : story.title);
        return (!urlKey.isEmpty() && shown.contains(urlKey))
                || (!titleKey.isEmpty() && shown.contains(titleKey));
    }

    static void rememberShownStories(Context c, List<Story> stories) {
        if (stories == null || stories.isEmpty()) return;
        Set<String> known = loadShownStoryKeys(c);
        StringBuilder added = new StringBuilder();
        for (Story story : stories) {
            String urlKey = storyUrlKey(story == null ? "" : story.url);
            String titleKey = storyTitleKey(story == null ? "" : story.title);
            if (!urlKey.isEmpty() && known.add(urlKey)) added.append(urlKey).append('\n');
            if (!titleKey.isEmpty() && known.add(titleKey)) added.append(titleKey).append('\n');
        }
        if (added.length() == 0) return;
        try (FileOutputStream out = new FileOutputStream(storyHistoryFile(c), true)) {
            out.write(added.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    private static String storyUrlKey(String value) {
        if (value == null) return "";
        String s = value.trim().toLowerCase(java.util.Locale.US);
        int hash = s.indexOf('#');
        if (hash >= 0) s = s.substring(0, hash);
        int query = s.indexOf('?');
        if (query >= 0) s = s.substring(0, query);
        while (s.endsWith("/") && s.length() > 1) s = s.substring(0, s.length() - 1);
        return s.isEmpty() ? "" : "u:" + s;
    }

    private static String storyTitleKey(String value) {
        if (value == null) return "";
        String s = value.toLowerCase(java.util.Locale.US)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        return s.isEmpty() ? "" : "t:" + s;
    }

    private static JSONObject encodeWeather(WeatherData w) throws org.json.JSONException {
        JSONObject root = new JSONObject();
        root.put("label", w.label);
        root.put("aqi",w.aqi).put("airTime",w.airTime).put("uv",w.uv).put("wind",w.wind);
        JSONArray hours = new JSONArray();
        for (WeatherData.Hour h : w.hours) {
            JSONObject o = new JSONObject();
            o.put("label", h.label); o.put("temp", h.temp); o.put("feelsLike", h.feelsLike); o.put("rain", h.rain); o.put("condition", h.condition);
            hours.put(o);
        }
        JSONArray days = new JSONArray();
        for (WeatherData.Day d : w.days) {
            JSONObject o = new JSONObject();
            o.put("label", d.label); o.put("high", d.high); o.put("low", d.low); o.put("rain", d.rain); o.put("condition", d.condition);
            days.put(o);
        }
        return root.put("hours", hours).put("days", days);
    }

    private static WeatherData loadLegacyWeather(Context c) {
        try { return decodeWeather(new JSONObject(prefs(c).getString("weather_cache", ""))); }
        catch (org.json.JSONException e) { return new WeatherData(); }
    }

    private static WeatherData decodeWeather(JSONObject root) {
        WeatherData w = new WeatherData();
        try {
            w.label = root.optString("label", "WEATHER");
            w.aqi=root.optInt("aqi",-1); w.airTime=root.optString("airTime","");
            w.uv=root.optInt("uv",-1); w.wind=root.optInt("wind",-1);
            JSONArray hours = root.optJSONArray("hours");
            if (hours != null) for (int i = 0; i < hours.length(); i++) {
                JSONObject o = hours.optJSONObject(i); if (o == null) continue;
                WeatherData.Hour h = new WeatherData.Hour();
                h.label = o.optString("label", ""); h.temp = o.optInt("temp"); h.feelsLike = o.has("feelsLike") ? o.optInt("feelsLike") : h.temp; h.rain = o.optInt("rain"); h.condition = o.optString("condition", "");
                w.hours.add(h);
            }
            JSONArray days = root.optJSONArray("days");
            if (days != null) for (int i = 0; i < days.length(); i++) {
                JSONObject o = days.optJSONObject(i); if (o == null) continue;
                WeatherData.Day d = new WeatherData.Day();
                d.label = o.optString("label", ""); d.high = o.optInt("high"); d.low = o.optInt("low"); d.rain = o.optInt("rain"); d.condition = o.optString("condition", "");
                w.days.add(d);
            }
            w.available = !w.hours.isEmpty() || !w.days.isEmpty();
        } catch (Exception ignored) {}
        return w;
    }
}
