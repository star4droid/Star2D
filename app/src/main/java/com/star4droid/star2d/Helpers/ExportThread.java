package com.star4droid.star2d.Helpers;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.appcompat.app.AlertDialog;
import axml.xml.AxmlUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.star4droid.star2d.Utils;
import com.star4droid.star2d.evo.R;
import java.util.ArrayList;
import java.util.Random;
import net.lingala.zip4j.ZipFile;
import com.star4droid.star2d.evo.BuildConfig;

public class ExportThread extends Thread {
	Context context;
	String apk_path ="/apk/template.apk";
	Uri export_path;
	String project;
	String dataDir;
	String export_temp;
	String[] manifest_values;
	com.star4droid.star2d.ui.export.ExportProgressDialog progress;
	long apkSize;
	com.star4droid.star2d.Adapters.ExportDialog.TargetPicker picker;
	/** The finished APK in the app's folder (exports/), installable from there. */
	java.io.File result;

	public ExportThread setPicker(com.star4droid.star2d.Adapters.ExportDialog.TargetPicker p){
		picker = p;
		return this;
	}
	String img;
	String state_prefix="";
	/** Export option: pack the small images into a few tileset pages (see TilesetPacker). */
	public static boolean mergeTilesets=false;
	/** Leave out the x86 / x86_64 libraries (phones are ARM): a smaller APK. */
	public static boolean armOnly=false;
	public static String TEMPLATE_NOT_FOUND="Template apk not found!";
	public ExportThread(Context ctx,String p,Uri savePath,String imgPath,String[] manifestV){
		context = ctx;
		// the waiting dialog (steps, progress, then the result); made here, on the UI thread
		progress = new com.star4droid.star2d.ui.export.ExportProgressDialog(ctx, manifestV != null && manifestV.length > 3 ? manifestV[3] : "");
		progress.show();
		//temp2 = FileUtil.getPackageDataDir(context)+export_path;
		apk_path = FileUtil.getPackageDataDir(context)+apk_path;
		project = p;
		export_path = savePath;
		dataDir = FileUtil.getPackageDataDir(context);
		export_temp = dataDir+"/exportTemp/";
		manifest_values = manifestV;
		try {
			java.io.File[] files = new java.io.File(project+"/icon/").listFiles();
			if(files != null && files.length > 0)
				for(java.io.File file:files){
					String name = file.getName().toLowerCase();
					if(name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")){
						img = file.getAbsolutePath();
						break;
					}
				}
		} catch(Exception ex){}
		//img = imgPath;
	}
	
	@Override
	public void run(){
		Looper.prepare();
		state_prefix="";
		try {
			/*
            if(!FileUtil.isExistFile(apk_path)){
				post(new Runnable(){
					@Override
					public void run(){
						onError(TEMPLATE_NOT_FOUND);
					}
				});
				return;
			}
            */
			// compile first: a project must never be exported without its dex (or with an old one)
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_compile","Compiling the game..."));
			CompileThread.Result build = CompileThread.buildNow(project);
			if(!build.ok){
				onError(buildErrorSummary(build));
				return;
			}
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_prepare","Preparing the project..."));
			
			FileUtil.deleteFile(export_temp+"/assets");
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_extract","Extracting the template files..."));
			//if(!FileUtil.isExistFile(dataDir+"/export.apk")) {
				FileUtil.writeFile(dataDir+"/export.apk","");
				Utils.extractAssetFile(context,"files/template.zip",dataDir+"/export.apk");
                //Utils.unzipf(dataDir+"/export.apk",export_temp,"");
			//}
			
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_prepare","Preparing the project..."));
			
			Utils.extractAssetFile(context,"files/empty.zip",export_temp+"/assets/project.zip");
			String source = project;
			if(mergeTilesets){
				// work on a copy: the project itself is never changed
				onProgress(com.star4droid.star2d.ui.Tr.t("export_p_merge","Merging images into tilesets..."));
				// the copy keeps the project's folder name: it is the root folder of the zip and the game looks for it
				String copyRoot = dataDir+"/exportProject";
				FileUtil.deleteFile(copyRoot);
				String copy = copyRoot+"/"+new java.io.File(project).getName();
				FileUtil.copyDir(project,copy);
				try { TilesetPacker.pack(new java.io.File(copy),null); source = copy; } catch(Throwable t){ source = project; }
			}
			Utils.zipf(source,export_temp+"/assets/project.zip","tulsgskdiensl626__Xxmoishs");
			if(!source.equals(project)) FileUtil.deleteFile(dataDir+"/exportProject");
			try {
				ZipFile zipFile=new ZipFile(export_temp+"/assets/project.zip","tulsgskdiensl626__Xxmoishs".toCharArray());
				zipFile.removeFile("Events");
				zipFile.removeFile("java");
				zipFile.removeFile("scripts");
                zipFile.removeFile("log");
			} catch(Exception exception){}
			// version name and game name are texts whatever they look like ("0.1", "2048", "Tom & Jerry")
			String[] mv = manifest_values.clone();
			mv[1] = ManifestValues.text(mv[1]);
			mv[3] = ManifestValues.text(mv[3]);
			String manifest = String.format(Utils.readAssetFile("java/manifest.xml",context),(Object[])mv);
			// ads (project ads.json): AdMob's parts of the manifest stay only when the game shows ads
			manifest = AdsExport.applyManifest(manifest, AdsExport.config(project));
			// a network game (NETWORK element / Network blocks) may wake the Wi-Fi multicast to find the rooms of the other phones
			if(NetExport.usesNetwork(project))
				manifest = NetExport.addMulticastPermission(manifest);
			// extra permissions chosen in the export dialog (saved in the project's permissions.txt)
			manifest = ExportPermissions.addTo(manifest, ExportPermissions.load(project));
			FileUtil.writeFile(export_temp+"/manifest",manifest);
			if (img != null && !img.isEmpty() && FileUtil.isExistFile(img)) {
            // The template's resources.arsc points at res/drawable/icon.jpg, so the custom icon must be stored under
            // exactly that name whatever its real format (Android decodes images by content, not by extension).
            String destinationPath = export_temp + "/res/drawable/icon.jpg";
        
            // Delete the placeholder file
            FileUtil.deleteFile(export_temp + "/res/drawable/icon.jpg");
        
            // Copy the file to the new destination with the correct extension
            FileUtil.copyFile(img, destinationPath);
        }

			// worlds made in World Builder (Mesh WORLD) need its pictures, models and effects in the game
			if(usesWorlds(project)){
				for(String d : new String[]{"tex","models","fx"}) copyAssetDir("wb/"+d, export_temp+"/assets/wb/"+d);
			}
			FileUtil.writeFile(export_temp+"/assets/version",""+new Random().nextInt(9999999));
			addScenesDex();
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_manifest","Writing the manifest..."));
			AxmlUtil.encodeFile(export_temp+"/manifest",export_temp+"/AndroidManifest.xml");
			java.nio.file.Path encoded = java.nio.file.Paths.get(export_temp, "AndroidManifest.xml");
			byte[] axml = java.nio.file.Files.readAllBytes(encoded);
			ManifestValues.unmark(axml);
			java.nio.file.Files.write(encoded, axml);
			FileUtil.moveFile(export_temp+"/manifest",dataDir+"/manifest.debug.xml");
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_build","Building the APK..."));
			//FileUtil.copyFile(apk_path,dataDir+"/export.apk");
			
			Utils.zipFolderContents(export_temp,dataDir+"/export.apk","");
			stripNatives(dataDir+"/export.apk");
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_sign","Signing..."));
			
			FileUtil.writeFile(dataDir+"/export.sign.apk","");
			SignUtil.sign(context,dataDir+"/export.apk",dataDir+"/export.sign.apk");
			onProgress(com.star4droid.star2d.ui.Tr.t("export_p_finish","Finishing..."));
			// the APK stays in the app's folder (exports/, only the last one is kept): Install works from there,
			// "Save to phone" copies it where the user picks
			java.io.File outDir = new java.io.File(dataDir, "exports");
			outDir.mkdirs();
			java.io.File[] olds = outDir.listFiles();
			if(olds != null) for(java.io.File f : olds) f.delete();
			String fileName = (manifest_values[3] == null || manifest_values[3].trim().isEmpty() ? new java.io.File(project).getName() : manifest_values[3].trim())
				.replaceAll("[\\\\/:*?\"<>|]", "_") + "-" + String.valueOf(manifest_values[1]).replaceAll("[\\\\/:*?\"<>|]", "_") + ".apk";
			result = new java.io.File(outDir, fileName);
			if(!new java.io.File(dataDir+"/export.sign.apk").renameTo(result)){
				FileUtil.copyFile(dataDir+"/export.sign.apk", result.getAbsolutePath());
				FileUtil.deleteFile(dataDir+"/export.sign.apk");
			}
			apkSize = result.length();
			// an old caller that chose the place first (Android 10 and older): copy it there too
			if(export_path != null)
				UriUtils.copyUriToUriChecked(context,Uri.fromFile(result),export_path);
			onSuccess(fileName);
		} catch(Exception ex){
			onError(Log.getStackTraceString(ex));
		}
	}
	
	/**
	 * Puts the compiled scenes (dex/scenes.dex) in the APK as classes(N+1).dex, N = the last classes*.dex of the template, so the game
	 * loads its scene classes straight from the APK. Without a dex the game keeps using the one inside project.zip.
	 */
	private void addScenesDex() throws Exception {
		java.io.File[] old = new java.io.File(export_temp).listFiles();
		if(old != null) for(java.io.File f : old) if(f.getName().matches("classes\\d*\\.dex")) f.delete();
		int last = 1;
		java.util.regex.Pattern pat = java.util.regex.Pattern.compile("classes(\\d*)\\.dex");
		for(Object h : new ZipFile(dataDir+"/export.apk").getFileHeaders()){
			java.util.regex.Matcher m = pat.matcher(((net.lingala.zip4j.model.FileHeader) h).getFileName());
			if(m.matches()) last = Math.max(last, m.group(1).isEmpty() ? 1 : Integer.parseInt(m.group(1)));
		}
		// ads on: the AdMob dex files come right after the template's (a game with ads must have them: no try / catch)
		if(AdsExport.enabled(project)){
			int n = AdsExport.addDex(context, export_temp, last+1);
			onProgress("Ads added as classes"+(last+1)+(n > 1 ? "-"+(last+n) : "")+".dex");
			last += n;
		}
		try {
			java.io.File dex = new java.io.File(project+"/dex/scenes.dex");
			if(!dex.isFile() || dex.length() == 0) return;
			FileUtil.copyFile(dex.getAbsolutePath(), export_temp+"/classes"+(last+1)+".dex");
			onProgress("Scenes added as classes"+(last+1)+".dex");
		} catch(Throwable t){
			onProgress("Scenes dex not added to the APK : "+t);
		}
	}
	
	/** Smaller APK: no Bullet (3D physics) library when the project has no 3D scene, no x86 libraries when asked. */
	private void stripNatives(String apk){
		try {
			boolean has3D = false;
			java.io.File[] cfgs = new java.io.File(project+"/configs").listFiles();
			if(cfgs != null) for(java.io.File f : cfgs){
				String t = FileUtil.readFile(f.getAbsolutePath());
				if(t != null && t.replace(" ","").contains("\"sceneType\":\"3D\"")) { has3D = true; break; }
			}
			ZipFile z = new ZipFile(apk);
			java.util.ArrayList<String> rm = new java.util.ArrayList<>();
			for(Object o : z.getFileHeaders()){
				String n = ((net.lingala.zip4j.model.FileHeader) o).getFileName();
				if(!n.startsWith("lib/")) continue;
				if(!has3D && n.endsWith("libgdx-bullet.so")) rm.add(n);
				else if(armOnly && (n.startsWith("lib/x86/") || n.startsWith("lib/x86_64/"))) rm.add(n);
			}
			if(!rm.isEmpty()) z.removeFiles(rm);
			if(!rm.isEmpty()) onProgress("Left out "+rm.size()+" native libraries"+(has3D?"":" (no 3D scene: no Bullet)"));
		} catch(Throwable t){
			onProgress("Native libraries kept: "+t);
		}
	}

	public void onSuccess(final String fileName){
		final java.io.File apk = result;
		post(()->progress.success(fileName, apkSize, ()->{
			android.os.StrictMode.setVmPolicy(new android.os.StrictMode.VmPolicy.Builder().build());
			ApkInstaller.installApplication(context, Uri.fromFile(apk));
		}, picker == null ? null : done -> picker.pick(fileName, target -> {
			if(target == null){ done.accept(null); return; }
			new Thread(() -> {
				String err = null;
				try { UriUtils.copyUriToUriChecked(context, Uri.fromFile(apk), target); } catch(Throwable t){ err = String.valueOf(t); }
				String where = null;
				if(err == null){
					try { where = FileUtil.convertUriToFilePath(context, target); } catch(Throwable ignored){}
					if(where == null || where.isEmpty()) where = String.valueOf(target.getLastPathSegment());
				}
				final String w = err == null ? where : null, e = err;
				post(() -> { if(e != null) com.star4droid.star2d.ui.Ui.toast(context, e); done.accept(w); });
			}).start();
		})));
	}
	
	/** "There are errors. Open the project and fix them." + the first error + "+N" for the others. */
	private String buildErrorSummary(CompileThread.Result build){
		StringBuilder sb = new StringBuilder(com.star4droid.star2d.ui.Tr.t("export_has_errors", "There are errors. Open the project and fix them."));
		java.util.List<com.star4droid.star2d.CodeEditor.smart.BuildError> errs = build.errors;
		if(errs != null && !errs.isEmpty()){
			com.star4droid.star2d.CodeEditor.smart.BuildError e = errs.get(0);
			String where = e.file == null ? "" : new java.io.File(e.file).getName() + (e.line > 0 ? ":" + e.line : "");
			sb.append("\n\n").append(where.isEmpty() ? "" : where + "\n").append(e.message == null ? "" : e.message.trim());
			if(errs.size() > 1) sb.append("\n+").append(errs.size() - 1);
		} else if(build.message != null && !build.message.trim().isEmpty()){
			String first = build.message.trim();
			int nl = first.indexOf('\n', 300);
			sb.append("\n\n").append(first.length() > 300 ? first.substring(0, nl > 0 ? Math.min(nl, 400) : 300) + "..." : first);
		}
		return sb.toString();
	}

	public void onError(final String message){
		post(()->progress.error(message));
	}
	
	public void onProgress(final String status){
		post(()->progress.progress(status));
	}
	
	public String getApkPath(){
		return apk_path;
	}
	
	public void post(Runnable runnable){
		new Handler(Looper.getMainLooper()).post(runnable);
	}

	/** The project has worlds of World Builder (folder worlds/ with .wbw files). */
	static boolean usesWorlds(String project){
		java.io.File[] w = new java.io.File(project, "worlds").listFiles((d, n) -> n.endsWith(".wbw"));
		return w != null && w.length > 0;
	}

	/** Copies a folder of the editor's assets into the game. */
	private void copyAssetDir(String from, String to){
		try {
			String[] list = context.getAssets().list(from);
			if(list == null || list.length == 0){
				new java.io.File(to).getParentFile().mkdirs();
				try (java.io.InputStream in = context.getAssets().open(from); java.io.OutputStream out = new java.io.FileOutputStream(to)) {
					byte[] b = new byte[16384];
					int n;
					while((n = in.read(b)) > 0) out.write(b, 0, n);
				}
				return;
			}
			new java.io.File(to).mkdirs();
			for(String n : list) copyAssetDir(from+"/"+n, to+"/"+n);
		} catch(Exception e){
			android.util.Log.e("Star2D", "export wb assets: "+e);
		}
	}
}
