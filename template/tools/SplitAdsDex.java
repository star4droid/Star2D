import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.MultiDexContainer;
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import com.android.tools.smali.dexlib2.writer.pool.TypePool;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Moves the ad network out of the template's dexes.
 *
 * usage: java -cp dexlib2... SplitAdsDex.java noads.apk full.apk out.apk ads.zip
 *
 *   noads.apk  the template built with -PnoAds (no AdMob)
 *   full.apk   the template built with AdMob
 *   out.apk    full.apk whose dexes keep only the classes the game needs without ads
 *   ads.zip    ads1.dex, ads2.dex...: the rest (AdMob SDK, its libraries, com.star4droid.template.ads.admob)
 *
 * Every class of noads.apk stays (scripts compiled on the phone, reflection and native code may use any of them).
 * A class that stays and refers to a class that would move brings that class back, until nothing that stays refers to
 * a moved class: a game without ads.zip can never miss a class.
 */
public class SplitAdsDex {
	public static void main(String[] a) throws Exception {
		if (a.length != 4) {
			System.err.println("usage: SplitAdsDex noads.apk full.apk out.apk ads.zip");
			System.exit(2);
		}
		File noAds = new File(a[0]), full = new File(a[1]), outApk = new File(a[2]), outAds = new File(a[3]);

		Set<String> base = new HashSet<>();
		for (ClassDef c : classes(noAds).values()) base.add(c.getType());
		LinkedHashMap<String, ClassDef> all = classes(full);
		Opcodes opcodes = Opcodes.forApi(21);

		Set<String> keep = new HashSet<>(), move = new HashSet<>();
		for (String t : all.keySet()) {
			if (t.startsWith("Lcom/star4droid/template/ads/admob/")) move.add(t);
			else if (base.contains(t)) keep.add(t);
			else move.add(t);
		}
		int movedInitially = move.size();

		// closure: what stays must find every class it names
		List<String> back = new ArrayList<>();
		while (true) {
			DexPool pool = new DexPool(opcodes);
			for (String t : keep) pool.internClass(all.get(t));
			List<String> needed = new ArrayList<>();
			for (Map.Entry<String, Integer> e : ((TypePool) pool.typeSection).getItems()) {
				String t = e.getKey();
				while (t.startsWith("[")) t = t.substring(1);
				if (move.contains(t)) needed.add(t);
			}
			if (needed.isEmpty()) break;
			for (String t : needed) {
				if (t.startsWith("Lcom/star4droid/template/ads/admob/"))
					throw new IllegalStateException("a class outside the ads dex refers to " + t + ": load it by reflection only");
				move.remove(t);
				keep.add(t);
				back.add(t);
			}
		}

		List<byte[]> mainDex = write(all, keep, opcodes);
		List<byte[]> adsDex = write(all, move, opcodes);
		if (adsDex.isEmpty()) throw new IllegalStateException("nothing to move: is AdMob in the full build?");

		// out.apk: everything of full.apk but its dexes, then the new dexes
		try (ZipFile zin = new ZipFile(full); ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(outApk))) {
			Enumeration<? extends ZipEntry> en = zin.entries();
			while (en.hasMoreElements()) {
				ZipEntry e = en.nextElement();
				if (e.getName().matches("classes\\d*\\.dex")) continue;
				byte[] data;
				try (InputStream in = zin.getInputStream(e)) { data = in.readAllBytes(); }
				put(zout, e.getName(), data, e.getMethod() == ZipEntry.STORED);
			}
			for (int i = 0; i < mainDex.size(); i++) put(zout, i == 0 ? "classes.dex" : "classes" + (i + 1) + ".dex", mainDex.get(i), false);
		}
		try (ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(outAds))) {
			for (int i = 0; i < adsDex.size(); i++) put(zout, "ads" + (i + 1) + ".dex", adsDex.get(i), false);
		}

		long mainBytes = 0, adsBytes = 0;
		for (byte[] b : mainDex) mainBytes += b.length;
		for (byte[] b : adsDex) adsBytes += b.length;
		System.out.println("classes kept   : " + keep.size() + " in " + mainDex.size() + " dex (" + mainBytes / 1024 + " KB)");
		System.out.println("classes moved  : " + move.size() + " in " + adsDex.size() + " dex (" + adsBytes / 1024 + " KB)");
		System.out.println("brought back   : " + back.size() + " of " + movedInitially);
		TreeSet<String> sorted = new TreeSet<>(back);
		int n = 0;
		for (String t : sorted) { if (n++ >= 40) { System.out.println("  ..."); break; } System.out.println("  " + t); }
		System.out.println("ads.zip        : " + outAds.length() / 1024 + " KB");
	}

	private static LinkedHashMap<String, ClassDef> classes(File apk) throws Exception {
		LinkedHashMap<String, ClassDef> out = new LinkedHashMap<>();
		MultiDexContainer<? extends DexBackedDexFile> c = DexFileFactory.loadDexContainer(apk, Opcodes.forApi(21));
		List<String> names = new ArrayList<>(c.getDexEntryNames());
		names.sort((x, y) -> Integer.compare(index(x), index(y)));
		for (String n : names) {
			for (ClassDef d : c.getEntry(n).getDexFile().getClasses())
				if (!out.containsKey(d.getType())) out.put(d.getType(), d);
		}
		return out;
	}

	private static int index(String dexName) {
		String d = dexName.replaceAll("\\D", "");
		return d.isEmpty() ? 1 : Integer.parseInt(d);
	}

	/** The classes in as few dexes as fit (65536 methods / fields / types each). */
	private static List<byte[]> write(Map<String, ClassDef> all, Set<String> which, Opcodes opcodes) throws Exception {
		List<byte[]> out = new ArrayList<>();
		DexPool pool = new DexPool(opcodes);
		int inPool = 0;
		for (Map.Entry<String, ClassDef> e : all.entrySet()) {
			if (!which.contains(e.getKey())) continue;
			pool.mark();
			pool.internClass(e.getValue());
			if (pool.hasOverflowed()) {
				pool.reset();
				out.add(bytes(pool));
				pool = new DexPool(opcodes);
				pool.internClass(e.getValue());
				inPool = 0;
			}
			inPool++;
		}
		if (inPool > 0) out.add(bytes(pool));
		return out;
	}

	private static byte[] bytes(DexPool pool) throws Exception {
		MemoryDataStore ds = new MemoryDataStore();
		pool.writeTo(ds);
		return Arrays.copyOf(ds.getBuffer(), ds.getSize());
	}

	private static void put(ZipOutputStream z, String name, byte[] data, boolean stored) throws Exception {
		ZipEntry e = new ZipEntry(name);
		e.setTime(315532800000L); // 1980-01-01: same bytes for the same input
		if (stored) {
			CRC32 crc = new CRC32();
			crc.update(data);
			e.setMethod(ZipEntry.STORED);
			e.setSize(data.length);
			e.setCompressedSize(data.length);
			e.setCrc(crc.getValue());
		}
		z.putNextEntry(e);
		z.write(data);
		z.closeEntry();
	}
}
