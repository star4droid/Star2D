package com.star4droid.star2d.Helpers;

import android.content.Context;

import com.star4droid.template.ads.AdsConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Ads in an exported game (docs/TEMPLATE.md, "Ads"). The template's manifest.xml has the parts only AdMob needs
 * between the lines {@code <!--ADS-->} and {@code <!--/ADS-->}; files/template_ads.zip has the AdMob dex files.
 */
public final class AdsExport {
	private AdsExport() {}

	public static final String BEGIN = "<!--ADS-->", END = "<!--/ADS-->", APP_ID_MARK = "ADMOB_APP_ID";

	public static AdsConfig config(String project) {
		File f = new File(project, AdsConfig.FILE);
		String text = f.isFile() ? FileUtil.readFile(f.getAbsolutePath()) : "";
		return AdsConfig.parse(text);
	}

	/** True when the game gets the ad network. */
	public static boolean enabled(String project) {
		return config(project).enabled;
	}

	/**
	 * The manifest of the game: without ads the marked parts go; with ads they stay and the app id is put in (the
	 * project's, or Google's test app id while test mode is on or none was entered).
	 */
	public static String applyManifest(String manifest, AdsConfig cfg) {
		boolean on = cfg != null && cfg.enabled;
		String appId = !on ? "" : (cfg.testMode || cfg.appId.isEmpty() ? AdsConfig.TEST_APP_ID : cfg.appId);
		StringBuilder out = new StringBuilder(manifest.length());
		boolean inside = false;
		for (String line : manifest.split("\n", -1)) {
			String t = line.trim();
			if (t.equals(BEGIN)) { inside = true; continue; }
			if (t.equals(END)) { inside = false; continue; }
			if (inside && !on) continue;
			out.append(on ? line.replace(APP_ID_MARK, appId) : line).append('\n');
		}
		return out.toString();
	}

	/** Writes ads1.dex, ads2.dex... of files/template_ads.zip as classes{first}.dex, classes{first+1}.dex... Returns how many. */
	public static int addDex(Context context, String folder, int first) throws Exception {
		List<String> written = new ArrayList<>();
		try (InputStream in = context.getAssets().open("files/template_ads.zip"); ZipInputStream z = new ZipInputStream(in)) {
			ArrayList<String> names = new ArrayList<>();
			ArrayList<byte[]> data = new ArrayList<>();
			ZipEntry e;
			byte[] buf = new byte[65536];
			while ((e = z.getNextEntry()) != null) {
				if (!e.getName().matches("ads\\d+\\.dex")) continue;
				java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
				int r;
				while ((r = z.read(buf)) > 0) bo.write(buf, 0, r);
				names.add(e.getName());
				data.add(bo.toByteArray());
			}
			// in their order: ads1, ads2...
			for (int i = 1; i <= names.size(); i++) {
				int k = names.indexOf("ads" + i + ".dex");
				if (k < 0) throw new IllegalStateException("template_ads.zip has no ads" + i + ".dex");
				String out = folder + "/classes" + (first + i - 1) + ".dex";
				try (FileOutputStream fo = new FileOutputStream(out)) { fo.write(data.get(k)); }
				written.add(out);
			}
		}
		if (written.isEmpty()) throw new IllegalStateException("template_ads.zip is empty");
		return written.size();
	}
}
