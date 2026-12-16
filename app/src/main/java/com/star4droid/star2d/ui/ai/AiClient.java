package com.star4droid.star2d.ui.ai;

import android.content.SharedPreferences;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * OpenAI-compatible chat client used for every provider (OpenRouter, Gemini's OpenAI endpoint,
 * OpenCode Zen, or any custom base URL). Streams tokens with Server-Sent Events.
 * Model lists are fetched live, so retired models never linger in the app.
 */
public class AiClient {

    public static class Provider {
        public final String id, name, baseUrl, keyPref, keyUrl, help;
        /** Which built-in endpoint this behaves like: openrouter | gemini | opencode | custom (model list filters, headers). */
        public final String kind;
        public final boolean needsKey;
        Provider(String id, String name, String baseUrl, String keyPref, String keyUrl, boolean needsKey, String help) {
            this(id, id, name, baseUrl, keyPref, keyUrl, needsKey, help);
        }
        Provider(String id, String kind, String name, String baseUrl, String keyPref, String keyUrl, boolean needsKey, String help) {
            this.id = id; this.kind = kind; this.name = name; this.baseUrl = baseUrl; this.keyPref = keyPref; this.keyUrl = keyUrl;
            this.needsKey = needsKey; this.help = help;
        }
    }

    public static final Provider[] PROVIDERS = {
            new Provider("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "openrouter_api_key",
                    "https://openrouter.ai/keys", true,
                    "One key for hundreds of models (many free, marked FREE). Create a key at openrouter.ai/keys."),
            new Provider("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini_api_key",
                    "https://aistudio.google.com/apikey", true,
                    "Free tier available. Create a key in Google AI Studio."),
            new Provider("opencode", "OpenCode Zen", "https://opencode.ai/zen/v1", "zen_api_key",
                    "https://opencode.ai/zen", true,
                    "OpenCode Zen gateway (has free models)."),
            new Provider("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1", "nvidia_api_key",
                    "https://build.nvidia.com", true,
                    "NVIDIA's model gateway (Llama, DeepSeek, Qwen, Nemotron...). Create a key at build.nvidia.com."),
            new Provider("custom", "Custom (OpenAI compatible)", "", "custom_api_key", "", false,
                    "Any OpenAI-compatible server: OpenAI, DeepSeek, Groq, Ollama, LM Studio... Set the base URL ending in /v1."),
    };

    public static Provider provider(String id) {
        for (Provider p : PROVIDERS) if (p.id.equals(id)) return p;
        return PROVIDERS[0];
    }

    public static class Model {
        public String id, name;
        public boolean free;
        @Override public String toString() { return (free ? "FREE · " : "") + (name == null || name.isEmpty() ? id : name); }
    }

    public interface Stream {
        void onToken(String text);
        void onDone(String full);
        void onError(String message);
        /** SUDA3D plan: cost line of the reply ("0.4 credits"). */
        default void onCost(String cost) {}
    }

    private final SharedPreferences prefs;
    private volatile HttpURLConnection current;
    private volatile boolean cancelled;

    private android.content.Context context;

    public AiClient(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    /** Needed for the SUDA3D plan (account prefs). */
    public void setContext(android.content.Context c) { this.context = c == null ? null : c.getApplicationContext(); }

    /** True when replies go through the SUDA3D plan (charged from the account's credits). */
    public boolean onPlan() { return context != null && com.star4droid.star2d.suda.Suda3D.aiUsesPlan(context); }

    /** SUDA3D plan: Anthropic Messages request via POST /ai/messages (not streamed); cost reported with onCost. */
    private void planChat(List<Msg> messages, Stream cb) {
        try {
            JsonObject body = new JsonObject();
            body.addProperty("model", com.star4droid.star2d.suda.Suda3D.prefs(context).getString("plan_ai_model",
                    com.star4droid.star2d.suda.SudaPlanPanel.AI_MODELS[0]));
            body.addProperty("max_tokens", 4096);
            body.addProperty("stream", false);
            StringBuilder system = new StringBuilder();
            JsonArray arr = new JsonArray();
            String lastRole = null;
            for (Msg m : messages) {
                if (m.role.equals("system")) { system.append(m.content).append('\n'); continue; }
                String role = m.role.equals("assistant") ? "assistant" : "user";
                if (role.equals(lastRole)) { // the Messages API wants alternating roles: merge
                    JsonObject prev = arr.get(arr.size() - 1).getAsJsonObject();
                    prev.addProperty("content", prev.get("content").getAsString() + "\n\n" + m.content);
                    continue;
                }
                if (arr.size() == 0 && role.equals("assistant")) continue;
                JsonObject o = new JsonObject();
                o.addProperty("role", role);
                o.addProperty("content", m.content);
                arr.add(o);
                lastRole = role;
            }
            if (system.length() > 0) body.addProperty("system", system.toString());
            body.add("messages", arr);
            JsonObject r = com.star4droid.star2d.suda.Suda3D.aiMessages(context, body);
            if (cancelled) { cb.onDone(""); return; }
            StringBuilder text = new StringBuilder();
            for (JsonElement e : r.has("content") && r.get("content").isJsonArray() ? r.getAsJsonArray("content") : new JsonArray()) {
                JsonObject b = e.getAsJsonObject();
                if ("text".equals(str(b, "type"))) text.append(str(b, "text"));
            }
            JsonObject s = r.has("suda3d") && r.get("suda3d").isJsonObject() ? r.getAsJsonObject("suda3d") : null;
            if (s != null && s.has("cost") && s.get("cost").isJsonObject()) {
                JsonObject cost = s.getAsJsonObject("cost");
                double cr = 0;
                try { cr = cost.get("credits").getAsDouble(); } catch (Exception ignored) {}
                cb.onCost(com.star4droid.star2d.ui.Tr.t("s3d_reply_cost", "Reply cost") + ": "
                        + com.star4droid.star2d.suda.Suda3D.fmtCredits(cr) + " " + com.star4droid.star2d.ui.Tr.t("s3d_credits", "credits")
                        + " · " + com.star4droid.star2d.ui.Tr.t("s3d_balance", "Balance") + ": "
                        + com.star4droid.star2d.suda.Suda3D.fmtCredits(com.star4droid.star2d.suda.Suda3D.credits(context)));
            }
            cb.onToken(text.toString());
            cb.onDone(text.toString());
        } catch (com.star4droid.star2d.suda.Suda3D.ApiException e) {
            if (e.noBalance()) cb.onError("NO_CREDITS");
            else cb.onError(e.getMessage());
        } catch (Exception e) {
            cb.onError(com.star4droid.star2d.suda.Suda3D.message(e));
        }
    }

    // ---------------------------------------------------------------- saved keys
    // The user saves any number of API keys, each with a name and an endpoint (one of PROVIDERS, or a custom URL);
    // several keys of the same endpoint are fine. One is selected (radio) and used for the chat.

    /** Prefs key of the saved keys: JSON array of {id, name, kind, url}. The key itself is in "ep_key_<id>", its model in "ai_model_ep_<id>". */
    public static final String ENDPOINTS_PREF = "ai_endpoints";
    public static final String EP_PREFIX = "ep_";

    private JsonArray endpointsJson() {
        if (!prefs.contains(ENDPOINTS_PREF)) migrate();
        JsonArray arr = new JsonArray();
        try {
            JsonElement e = JsonParser.parseString(prefs.getString(ENDPOINTS_PREF, "[]"));
            if (e.isJsonArray()) arr = e.getAsJsonArray();
        } catch (Exception ignored) {}
        if (!prefs.getBoolean(TRIAL_PREF, false)) arr = seedTrials(arr);
        return arr;
    }

    // ---- trial keys: free keys (no paid credit on them) so anyone can try the assistant right away; added once, the
    // user may delete them like any other key
    /** OpenRouter's Free Models Router: picks one of the free models for each request. */
    public static final String OPENROUTER_FREE_ROUTER = "openrouter/free";
    private static final String TRIAL_PREF = "ai_trial_keys_v1";
    private static final String[][] TRIALS = {
            // {kind, name, key, model ("" = the first FREE model of the list, picked on first use)}
            {"openrouter", "OpenRouter (free trial key)", com.star4droid.star2d.evo.BuildConfig.AI_TRIAL_OPENROUTER, OPENROUTER_FREE_ROUTER},
            {"opencode", "OpenCode Zen (free trial key)", com.star4droid.star2d.evo.BuildConfig.AI_TRIAL_OPENCODE, ""},
    };

    private JsonArray seedTrials(JsonArray arr) {
        SharedPreferences.Editor ed = prefs.edit();
        long n = System.currentTimeMillis();
        String first = null;
        for (String[] t : TRIALS) {
            if (t[2] == null || t[2].isEmpty()) continue;   // this build has no such key (not set in the build secrets)
            String id = "trial" + Long.toString(n++, 36);
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("name", t[1]);
            o.addProperty("kind", t[0]);
            o.addProperty("url", "");
            o.addProperty("trial", true);
            arr.add(o);
            ed.putString("ep_key_" + id, t[2]);
            if (!t[3].isEmpty()) ed.putString("ai_model_" + EP_PREFIX + id, t[3]);
            if (first == null) first = EP_PREFIX + id;
        }
        // nothing chosen yet (or the old choice is gone): start on the first trial key
        String cur = prefs.getString("ai_provider", "");
        boolean curOk = false;
        for (JsonElement e : arr) if (e.isJsonObject() && cur.equals(EP_PREFIX + str(e.getAsJsonObject(), "id"))) curOk = true;
        if (!curOk && first != null) ed.putString("ai_provider", first);
        // marked as done only when a key was added, so a later build that has the keys still offers them
        ed.putString(ENDPOINTS_PREF, arr.toString()).putBoolean(TRIAL_PREF, first != null).apply();
        return arr;
    }

    /** True for the built-in free trial keys. */
    public boolean isTrial(Provider p) {
        if (!isEndpoint(p)) return false;
        JsonObject f = endpointFields(p.id);
        return f.has("trial") && f.get("trial").getAsBoolean();
    }

    /**
     * The model to use when none was chosen (blocking, off the UI thread): OpenRouter's Free Models Router, otherwise the
     * first model with "free" in its id or name, otherwise the first FREE one. Saved as the key's model; "" if none.
     */
    public String autoModel(Provider p) {
        if (p.kind.equals("openrouter")) { setModel(p, OPENROUTER_FREE_ROUTER); return OPENROUTER_FREE_ROUTER; }
        try {
            List<Model> all = listModels(p);
            Model pick = null;
            for (Model m : all) {
                String s = (m.id + " " + (m.name == null ? "" : m.name)).toLowerCase(Locale.ROOT);
                if (s.contains("free")) { pick = m; break; }
            }
            if (pick == null) for (Model m : all) if (m.free) { pick = m; break; }
            if (pick != null) { setModel(p, pick.id); return pick.id; }
        } catch (Exception ignored) {}
        return "";
    }

    /** Older versions kept one key per provider: each one that was set becomes a saved key (the selected one stays selected). */
    private void migrate() {
        JsonArray arr = new JsonArray();
        SharedPreferences.Editor ed = prefs.edit();
        String old = prefs.getString("ai_provider", "openrouter");
        long n = System.currentTimeMillis();
        for (Provider pr : PROVIDERS) {
            String k = prefs.getString(pr.keyPref, "").trim();
            String url = pr.id.equals("custom") ? prefs.getString("custom_base_url", "").trim() : "";
            if (k.isEmpty() && url.isEmpty()) continue;
            String id = Long.toString(n++, 36);
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("name", pr.id.equals("custom") ? "Custom" : pr.name);
            o.addProperty("kind", pr.id);
            o.addProperty("url", url);
            arr.add(o);
            ed.putString("ep_key_" + id, k);
            String model = prefs.getString("ai_model_" + pr.id, "");
            if (!model.isEmpty()) ed.putString("ai_model_" + EP_PREFIX + id, model);
            if (pr.id.equals(old)) ed.putString("ai_provider", EP_PREFIX + id);
        }
        ed.putString(ENDPOINTS_PREF, arr.toString()).apply();
    }

    /** The built-in endpoint of that kind (custom for an unknown one). */
    public static Provider kind(String kind) {
        for (Provider p : PROVIDERS) if (p.id.equals(kind)) return p;
        return PROVIDERS[PROVIDERS.length - 1];
    }

    /** The saved keys, in the order they were added. */
    public List<Provider> endpoints() {
        ArrayList<Provider> out = new ArrayList<>();
        for (JsonElement e : endpointsJson()) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String id = str(o, "id");
            if (id.isEmpty()) continue;
            Provider k = kind(str(o, "kind").isEmpty() ? "custom" : str(o, "kind"));
            String url = k.id.equals("custom") ? str(o, "url") : k.baseUrl, name = str(o, "name");
            out.add(new Provider(EP_PREFIX + id, k.id, name.isEmpty() ? k.name : name, url, "ep_key_" + id, k.keyUrl, k.needsKey,
                    k.id.equals("custom") ? url : k.name));
        }
        return out;
    }

    /** Raw fields of a saved key for the edit screen: {name, kind, url}. */
    public JsonObject endpointFields(String providerId) {
        String id = providerId != null && providerId.startsWith(EP_PREFIX) ? providerId.substring(EP_PREFIX.length()) : "";
        for (JsonElement e : endpointsJson()) if (e.isJsonObject() && id.equals(str(e.getAsJsonObject(), "id"))) return e.getAsJsonObject();
        return new JsonObject();
    }

    /** A saved key by id; when there is none, an empty OpenRouter entry (so the app asks for a key). */
    public Provider find(String id) {
        List<Provider> all = endpoints();
        for (Provider p : all) if (p.id.equals(id)) return p;
        return all.isEmpty() ? NONE : all.get(0);
    }

    /** Stand-in when no key is saved: needs a key, and has none (never the old per-provider keys). */
    public static final Provider NONE = new Provider("none", "openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "__no_saved_key__",
            "https://openrouter.ai/keys", true, "");

    public static boolean isEndpoint(Provider p) { return p != null && p.id.startsWith(EP_PREFIX); }

    /** Adds (providerId null) or changes a saved key; returns its id. kind: openrouter | gemini | opencode | custom (url used). Stored on this device only. */
    public String saveEndpoint(String providerId, String name, String kind, String url, String key) {
        JsonArray arr = endpointsJson();
        String id = providerId != null && providerId.startsWith(EP_PREFIX) ? providerId.substring(EP_PREFIX.length()) : null;
        url = url == null ? "" : url.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        JsonObject target = null;
        if (id != null) for (JsonElement e : arr) if (e.isJsonObject() && id.equals(str(e.getAsJsonObject(), "id"))) target = e.getAsJsonObject();
        if (target == null) {
            long n = System.currentTimeMillis();
            while (true) { // unique even when two keys are added in the same millisecond
                String cand = Long.toString(n, 36);
                boolean used = false;
                for (JsonElement e : arr) if (e.isJsonObject() && cand.equals(str(e.getAsJsonObject(), "id"))) used = true;
                if (!used) { id = cand; break; }
                n++;
            }
            target = new JsonObject();
            target.addProperty("id", id);
            arr.add(target);
        }
        String oldKind = str(target, "kind");
        if (target.has("trial") && !prefs.getString("ep_key_" + id, "").equals(key == null ? "" : key.trim())) target.remove("trial"); // their own key now
        target.addProperty("name", name == null ? "" : name.trim());
        target.addProperty("kind", kind(kind).id);
        target.addProperty("url", kind(kind).id.equals("custom") ? url : "");
        SharedPreferences.Editor ed = prefs.edit().putString(ENDPOINTS_PREF, arr.toString()).putString("ep_key_" + id, key == null ? "" : key.trim());
        if (!oldKind.isEmpty() && !oldKind.equals(kind(kind).id)) ed.remove("ai_model_" + EP_PREFIX + id); // another server: its models differ
        ed.apply();
        return EP_PREFIX + id;
    }

    /** Deletes a saved key with its model choice; the first remaining key becomes the selected one. */
    public void deleteEndpoint(String providerId) {
        if (providerId == null || !providerId.startsWith(EP_PREFIX)) return;
        String id = providerId.substring(EP_PREFIX.length());
        JsonArray arr = endpointsJson(), keep = new JsonArray();
        for (JsonElement e : arr) if (!(e.isJsonObject() && id.equals(str(e.getAsJsonObject(), "id")))) keep.add(e);
        SharedPreferences.Editor ed = prefs.edit().putString(ENDPOINTS_PREF, keep.toString()).remove("ep_key_" + id).remove("ai_model_" + providerId);
        if (providerId.equals(prefs.getString("ai_provider", ""))) {
            if (keep.size() > 0) ed.putString("ai_provider", EP_PREFIX + str(keep.get(0).getAsJsonObject(), "id"));
            else ed.remove("ai_provider");
        }
        ed.apply();
    }

    /** Selects a saved key for the chat. */
    public void select(String providerId) { prefs.edit().putString("ai_provider", providerId).apply(); }

    public String providerId() { return provider().id; }
    public Provider provider() {
        endpointsJson(); // migrates old settings first
        return find(prefs.getString("ai_provider", ""));
    }
    public String key(Provider p) { return prefs.getString(p.keyPref, ""); }
    public String model() { return model(provider()); }
    public String model(Provider p) {
        String m = prefs.getString("ai_model_" + p.id, "");
        // OpenRouter with no model chosen: the Free Models Router
        if (m.isEmpty() && p.kind.equals("openrouter") && isEndpoint(p)) return OPENROUTER_FREE_ROUTER;
        return m;
    }
    public void setModel(Provider p, String model) { prefs.edit().putString("ai_model_" + p.id, model).apply(); }

    public String baseUrl(Provider p) {
        if (p.kind.equals("custom")) {
            String u = isEndpoint(p) ? (p.baseUrl == null ? "" : p.baseUrl.trim()) : prefs.getString("custom_base_url", "").trim();
            while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
            return u;
        }
        return p.baseUrl;
    }

    public void cancel() {
        cancelled = true;
        HttpURLConnection c = current;
        if (c != null) try { c.disconnect(); } catch (Exception ignored) {}
    }

    /** Fetch the provider's model list (blocking; call off the UI thread). */
    public List<Model> listModels(Provider p) throws Exception {
        try {
            return listModelsFrom(p, null);
        } catch (Exception e) {
            if (!p.kind.equals("gemini")) throw e;
            // fallback: Gemini native model list
            return listModelsFrom(p, "https://generativelanguage.googleapis.com/v1beta/models?pageSize=200&key=" + key(p));
        }
    }

    private List<Model> listModelsFrom(Provider p, String url) throws Exception {
        String base = baseUrl(p);
        if (base.isEmpty()) throw new Exception("Set the base URL first");
        HttpURLConnection c = (HttpURLConnection) new URL(url != null ? url : base + "/models").openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        String key = key(p);
        if (!key.isEmpty() && url == null) c.setRequestProperty("Authorization", "Bearer " + key);
        int code = c.getResponseCode();
        String body = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
        if (code >= 400) throw new Exception(errorMessage(code, body));
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray data = root.has("data") ? root.getAsJsonArray("data") : (root.has("models") ? root.getAsJsonArray("models") : new JsonArray());
        ArrayList<Model> out = new ArrayList<>();
        for (JsonElement e : data) {
            JsonObject o = e.getAsJsonObject();
            Model m = new Model();
            m.id = str(o, "id");
            if (m.id.isEmpty()) m.id = str(o, "name");
            if (m.id.startsWith("models/")) m.id = m.id.substring(7);
            m.name = str(o, "name");
            if (m.name.startsWith("models/")) m.name = m.name.substring(7);
            String low = m.id.toLowerCase(Locale.ROOT);
            if (p.kind.equals("gemini") && (!low.contains("gemini") || low.contains("embedding") || low.contains("image")
                    || low.contains("tts") || low.contains("audio") || low.contains("live") || low.contains("robotics"))) continue;
            if (p.kind.equals("openrouter")) {
                try {
                    JsonObject pr = o.getAsJsonObject("pricing");
                    m.free = "0".equals(str(pr, "prompt")) && "0".equals(str(pr, "completion"));
                } catch (Exception ignored) {}
                try {
                    JsonArray outMods = o.getAsJsonObject("architecture").getAsJsonArray("output_modalities");
                    boolean text = false;
                    for (JsonElement om : outMods) if ("text".equals(om.getAsString())) text = true;
                    if (!text) continue;
                } catch (Exception ignored) {}
            } else if (low.endsWith("-free") || low.endsWith(":free")) m.free = true;
            out.add(m);
        }
        Collections.sort(out, (a, b) -> a.free != b.free ? (a.free ? -1 : 1) : a.toString().compareToIgnoreCase(b.toString()));
        return out;
    }

    /** One message of the conversation. role: system | user | assistant */
    public static class Msg {
        public final String role, content;
        public Msg(String role, String content) { this.role = role; this.content = content; }
    }

    /** Stream a chat completion (blocking; call off the UI thread). */
    public void chat(List<Msg> messages, Stream cb) {
        cancelled = false;
        if (onPlan()) { planChat(messages, cb); return; }
        Provider p = provider();
        String model = model();
        StringBuilder full = new StringBuilder();
        try {
            if (p.needsKey && key(p).isEmpty()) throw new Exception("NO_KEY");
            if (model.isEmpty()) throw new Exception("NO_MODEL");
            String base = baseUrl(p);
            if (base.isEmpty()) throw new Exception("Set the base URL in AI settings");
            JsonObject body = new JsonObject();
            body.addProperty("model", model);
            body.addProperty("stream", true);
            float temp = prefs.getFloat("ai_temperature", 0.4f);
            body.addProperty("temperature", temp);
            JsonArray arr = new JsonArray();
            for (Msg m : messages) {
                JsonObject o = new JsonObject();
                o.addProperty("role", m.role);
                o.addProperty("content", m.content);
                arr.add(o);
            }
            body.add("messages", arr);

            HttpURLConnection c = (HttpURLConnection) new URL(base + "/chat/completions").openConnection();
            current = c;
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(30000);
            c.setReadTimeout(180000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "text/event-stream");
            String key = key(p);
            if (!key.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + key);
            if (p.kind.equals("openrouter")) {
                c.setRequestProperty("HTTP-Referer", "https://github.com/star4droid/Star2D");
                c.setRequestProperty("X-Title", "Star2D Engine");
            }
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = c.getResponseCode();
            if (code >= 400) throw new Exception(errorMessage(code, readAll(c.getErrorStream())));
            String ctype = c.getContentType() == null ? "" : c.getContentType();
            if (!ctype.contains("event-stream")) {
                // some servers ignore stream=true
                String txt = readAll(c.getInputStream());
                JsonObject o = JsonParser.parseString(txt).getAsJsonObject();
                String content = o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
                cb.onToken(content);
                cb.onDone(content);
                return;
            }
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (!cancelled && (line = r.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith(":")) continue;
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if (data.equals("[DONE]")) break;
                    try {
                        JsonObject o = JsonParser.parseString(data).getAsJsonObject();
                        if (o.has("error")) throw new Exception(errorMessage(0, data));
                        JsonArray ch = o.getAsJsonArray("choices");
                        if (ch == null || ch.size() == 0) continue;
                        JsonObject c0 = ch.get(0).getAsJsonObject();
                        if (c0.has("error")) throw new Exception(errorMessage(0, c0.get("error").toString()));
                        JsonObject delta = c0.has("delta") ? c0.getAsJsonObject("delta") : null;
                        if (delta != null && delta.has("content") && !delta.get("content").isJsonNull()) {
                            String t = delta.get("content").getAsString();
                            if (!t.isEmpty()) {
                                full.append(t);
                                cb.onToken(t);
                            }
                        }
                    } catch (com.google.gson.JsonParseException ignored) {}
                }
            }
            if (cancelled) cb.onDone(full.toString() + (full.length() > 0 ? "\n\n_(stopped)_" : ""));
            else cb.onDone(full.toString());
        } catch (Exception e) {
            if (cancelled) cb.onDone(full.toString());
            else cb.onError(e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            current = null;
        }
    }

    static String errorMessage(int code, String body) {
        String msg = body;
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el.isJsonArray() && el.getAsJsonArray().size() > 0) el = el.getAsJsonArray().get(0);
            JsonObject o = el.getAsJsonObject();
            if (o.has("error")) {
                JsonElement e = o.get("error");
                msg = e.isJsonObject() && e.getAsJsonObject().has("message") ? e.getAsJsonObject().get("message").getAsString() : e.toString();
            } else if (o.has("message")) msg = o.get("message").getAsString();
        } catch (Exception ignored) {}
        if (code == 401 || code == 403) return "Invalid or missing API key (" + code + "): " + msg;
        if (code == 429) return "Rate limit / quota reached (429). Wait a bit or pick another model. " + msg;
        if (code == 404) return "Model or URL not found (404). Pick another model. " + msg;
        return (code > 0 ? "HTTP " + code + ": " : "") + msg;
    }

    static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            return sb.toString();
        }
    }

    public static String str(JsonObject o, String k) {
        try {
            JsonElement e = o.get(k);
            return e == null || e.isJsonNull() ? "" : e.getAsString();
        } catch (Exception ex) {
            return "";
        }
    }
}
