package com.star4droid.star2d.Adapters;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.star4droid.star2d.editor.TestApp;
import com.star4droid.star2d.editor.ui.sub.ConfirmDialog;
import com.star4droid.template.Utils.Utils;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class UpdateChecker {

    private static final String CURRENT_VERSION = "0.2.8";
    private static final String CHECK_UPDATE_URL = "https://raw.githubusercontent.com/star4droid/Star2D/refs/heads/master/assets/latest.version"; 
    private static final String UPDATE_PAGE_URL = "https://github.com/star4droid/Star2D/releases/"; 

    public static void checkForUpdate(TestApp testApp) {
        ExecutorService executorService = Executors.newSingleThreadExecutor();
        
        executorService.execute(() -> {
            String found = null;
            try { found = fetchLatestVersion(); } catch(Throwable ignored){}
            final String latestVersion = found;
            if(Gdx.app == null) return; // closed meanwhile
            // no storage permission, or the storage is full: the check goes on without its file
            if(latestVersion!=null) save("update/latest.txt","version : "+latestVersion+"\n");
            Gdx.app.postRunnable(() -> {
                if (latestVersion != null && isLarger(latestVersion, CURRENT_VERSION)) {
                    save("update/"+CURRENT_VERSION+".txt",latestVersion);
					showUpdateDialog(testApp);
                }
            });
        });
    }
	
	private static void save(String file,String text){
		try { Gdx.files.external(file).writeString(text,false); } catch(Throwable ignored){}
	}
	
	private static boolean isLarger(String first,String second){
		first = getNums(first);
		second = getNums(second);
		try {
			int f = Utils.getInt(first),
				s = Utils.getInt(second);
			return f > s;
		} catch(Exception ex){}
		return false;
	}
	
	private static String getNums(String str){
		StringBuilder sb = new StringBuilder();
		for(char c:str.toCharArray()){
			if("0123456789".contains(c+"")){
				sb.append(c);
			}
		}
		return sb.toString();
	}

    private static String fetchLatestVersion() {
        String response = null;
		try { FileHandle oldFolder = Gdx.files.external("logs/update"); if(oldFolder.exists()) oldFolder.deleteDirectory(); } catch(Throwable ignored){}
		FileHandle folder = Gdx.files.external("update");
		FileHandle version = folder.child(CURRENT_VERSION+".txt");
		if(folder.exists() && folder.isDirectory() && version.exists() && !version.readString().equals("")){
			return version.readString();
		} else if(folder.exists() && folder.isDirectory())
			folder.deleteDirectory();
        try {
            URL url = new URL(CHECK_UPDATE_URL);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);

            int responseCode = connection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }
                reader.close();
                response = result.toString().trim();
            } else {
                com.star4droid.star2d.logs.Logs.editor("update", "response not ok");
            }
            connection.disconnect();
        } catch (Exception e) {
            e.printStackTrace();
			if(!e.toString().toLowerCase().contains("no address"))
            	com.star4droid.star2d.logs.Logs.editor("update", "Error : "+e);
           // throw new RuntimeException(e.toString());
        }
        return response;
    }

    private static void showUpdateDialog(TestApp app) {
		if(app.getProjectsStage()!=null)
		new ConfirmDialog("Update Available","Update Available!\nDo you want to update ?",ok->{
			if(ok){
				Gdx.net.openURI(UPDATE_PAGE_URL);
			}
		}).show(app.getProjectsStage());
		/*new MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.update_needed))
                .setMessage(context.getString(R.string.update_needed))
                .setCancelable(false)
                .setNegativeButton(context.getString(R.string.close), (dialog, which) -> dialog.dismiss())
                .setPositiveButton(context.getString(R.string.update), (dialog, which) -> {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_PAGE_URL));
                    context.startActivity(browserIntent);
                })
                .show();
		*/
    }
}