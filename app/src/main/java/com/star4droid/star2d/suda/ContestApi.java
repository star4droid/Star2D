package com.star4droid.star2d.suda;

import android.content.Context;

import com.google.gson.JsonObject;

import java.io.File;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.RequestBody;

/** Contest and live chat endpoints of the server. All blocking: run on Suda3D.IO. Pages go through PageCache (few requests). */
public final class ContestApi {
    private ContestApi() {}

    private static Request.Builder rd(Context c, String path) throws Exception {
        Request.Builder b = Suda3D.base(c, path, false);
        if (Suda3D.loggedIn(c)) b.header("Authorization", "Bearer " + Suda3D.key(c));
        return b;
    }

    // ------------------------------------------------------------------ contests
    public static JsonObject list(Context c, String state, int page) throws Exception {
        return Suda3D.exec(rd(c, "/contests?state=" + state + "&page=" + page).get().build());
    }

    public static JsonObject get(Context c, long id) throws Exception {
        return Suda3D.exec(rd(c, "/contests/" + id).get().build());
    }

    public static JsonObject entries(Context c, long id, String status, int page) throws Exception {
        return Suda3D.exec(rd(c, "/contests/" + id + "/entries?page=" + page + (status == null ? "" : "&status=" + status)).get().build());
    }

    public static JsonObject enter(Context c, long id, long projectId) throws Exception {
        JsonObject b = new JsonObject();
        b.addProperty("project_id", projectId);
        return Suda3D.call(c, "POST", "/contests/" + id + "/enter", b, true);
    }

    public static void withdraw(Context c, long id, long entry) throws Exception {
        Suda3D.call(c, "DELETE", "/contests/" + id + "/entries/" + entry, null, true);
    }

    /** Moderators: create (id 0) or edit. Fields are form values; banner = a picture file (or null). */
    public static JsonObject save(Context c, long id, Map<String, String> fields, File banner) throws Exception {
        MultipartBody.Builder m = new MultipartBody.Builder().setType(MultipartBody.FORM);
        for (Map.Entry<String, String> e : fields.entrySet()) m.addFormDataPart(e.getKey(), e.getValue() == null ? "" : e.getValue());
        if (banner != null) m.addFormDataPart("banner", banner.getName(), RequestBody.create(banner, MediaType.parse("image/jpeg")));
        Request r = Suda3D.base(c, id > 0 ? "/contests/" + id : "/contests", true).post(m.build()).build();
        return Suda3D.exec(Suda3D.http().newBuilder().writeTimeout(120, java.util.concurrent.TimeUnit.SECONDS).build(), r);
    }

    /** Moderators: a new contest is published hidden; show it to users (false) or hide it again (true). */
    public static JsonObject setHidden(Context c, long id, boolean hidden) throws Exception {
        JsonObject b = new JsonObject();
        b.addProperty("hidden", hidden);
        return Suda3D.call(c, "POST", "/contests/" + id + "/visibility", b, true);
    }

    public static JsonObject end(Context c, long id) throws Exception { return Suda3D.call(c, "POST", "/contests/" + id + "/end", null, true); }

    public static JsonObject stop(Context c, long id, String reason) throws Exception {
        JsonObject b = new JsonObject();
        b.addProperty("reason", reason);
        return Suda3D.call(c, "POST", "/contests/" + id + "/stop", b, true);
    }

    public static JsonObject results(Context c, long id) throws Exception { return Suda3D.call(c, "POST", "/contests/" + id + "/results", null, true); }

    public static void delete(Context c, long id) throws Exception { Suda3D.call(c, "DELETE", "/contests/" + id, null, true); }

    public static JsonObject judge(Context c, long id, long entry, String status, String reason, int place) throws Exception {
        JsonObject b = new JsonObject();
        b.addProperty("status", status);
        if (reason != null) b.addProperty("reason", reason);
        if (place > 0) b.addProperty("place", place);
        return Suda3D.call(c, "POST", "/contests/" + id + "/entries/" + entry, b, true);
    }

    public static JsonObject methods(Context c) throws Exception { return Suda3D.call(c, "GET", "/contests/payment-methods", null, true); }

    public static JsonObject saveMethod(Context c, long id, String name, String details) throws Exception {
        JsonObject b = new JsonObject();
        if (id > 0) b.addProperty("id", id);
        b.addProperty("name", name);
        b.addProperty("details", details);
        return Suda3D.call(c, "POST", "/contests/payment-methods", b, true);
    }

    public static void deleteMethod(Context c, long id) throws Exception { Suda3D.call(c, "DELETE", "/contests/payment-methods/" + id, null, true); }

    // ------------------------------------------------------------------ live chat
    public static JsonObject chat(Context c, long user, long before) throws Exception {
        String q = before > 0 ? "?before=" + before : "";
        return Suda3D.call(c, "GET", user > 0 ? "/support/threads/" + user + "/messages" + q : "/support/messages" + q, null, true);
    }

    public static JsonObject threads(Context c, int page, String q) throws Exception {
        return Suda3D.call(c, "GET", "/support/threads?page=" + page + (q == null || q.isEmpty() ? "" : "&q=" + CommunityApi.enc(q)), null, true);
    }

    /** A message: text, and / or a picture, and / or a private project (zip). */
    public static JsonObject send(Context c, long user, String body, File image, File project, String projectName) throws Exception {
        MultipartBody.Builder m = new MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("body", body == null ? "" : body);
        if (image != null) m.addFormDataPart("image", image.getName(), RequestBody.create(image, MediaType.parse("image/jpeg")));
        if (project != null) {
            m.addFormDataPart("project", "project.zip", RequestBody.create(project, MediaType.parse("application/zip")));
            m.addFormDataPart("project_name", projectName == null ? "project" : projectName);
        }
        Request r = Suda3D.base(c, user > 0 ? "/support/threads/" + user + "/messages" : "/support/messages", true).post(m.build()).build();
        return Suda3D.exec(Suda3D.http().newBuilder().writeTimeout(180, java.util.concurrent.TimeUnit.SECONDS).build(), r);
    }

    /** Signed request headers for the chat pictures / files (they are private). */
    public static com.bumptech.glide.load.model.GlideUrl authed(Context c, String url) {
        return new com.bumptech.glide.load.model.GlideUrl(url, new com.bumptech.glide.load.model.LazyHeaders.Builder()
                .addHeader("Authorization", "Bearer " + Suda3D.key(c)).build());
    }

    public static void download(Context c, String url, File dest) throws Exception {
        Request r = new Request.Builder().url(url).header("Authorization", "Bearer " + Suda3D.key(c)).get().build();
        try (okhttp3.Response resp = Suda3D.http().newCall(r).execute()) {
            if (resp.code() == 410) throw new Suda3D.ApiException(410, "file_expired", com.star4droid.star2d.ui.Tr.t("lc_expired", "This file is no longer available."));
            if (!resp.isSuccessful() || resp.body() == null) throw new Suda3D.ApiException(resp.code(), "http_" + resp.code(), Suda3D.friendly("http_" + resp.code(), resp.code()));
            try (java.io.InputStream in = resp.body().byteStream(); java.io.FileOutputStream out = new java.io.FileOutputStream(dest)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        }
    }
}
