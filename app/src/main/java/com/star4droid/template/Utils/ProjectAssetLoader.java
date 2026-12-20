package com.star4droid.template.Utils;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g3d.particles.ParticleEffect;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.star4droid.star2d.Helpers.Project;
import java.io.File;
import com.badlogic.gdx.assets.loaders.resolvers.AbsoluteFileHandleResolver;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;

public class ProjectAssetLoader extends AssetManager {
	Project project;
	AssetsLoadListener loadListener;
	boolean isListenerCalled = false;
	public ProjectAssetLoader(Project p){
	    super(new AbsoluteFileHandleResolver());
	    setLoader(TiledMap.class, new TmxMapLoader(new AbsoluteFileHandleResolver()));
		load(p);
	}
	
	public void load(Project p){
		this.project = p;
		AtlasIndex.init(p, this);
		GameStrings.init(p);
		setErrorListener((descriptor,error)->{
			Utils.Log("assets load error : \nfile : "+descriptor.fileName,Utils.getStackTraceString(error));
		});
		load(new File(project.getImagesPath()),Texture.class);
		load(new File(project.getImagesPath()),TiledMap.class);
		//load(new File(project.get("files")),null);
		load(new File(project.get("sounds")),Music.class);
	}
	
	public ProjectAssetLoader setAssetsLoadListener(AssetsLoadListener listener){
		isListenerCalled = false;
		loadListener = listener;
		//if(update()) listener.onLoad();
		return this;
	}
	
	public void setProject(Project p){
		project = p;
	}
	
	@Override
	public boolean update() {
		boolean ends = super.update();
		if(ends && loadListener!=null && !isListenerCalled){
			loadListener.onLoad();
			isListenerCalled = true;
		}
		return ends;
	}
	
	@Override
	public void finishLoading() {
		super.finishLoading();
		if(loadListener!=null) loadListener.onLoad();
	}
	
	public void loadFile(String file,Class<?> Type){
		// name.9.png is drawn through NinePatchLoader (cropped, with stretch splits), not as a plain Texture
		if(NinePatchLoader.is9(file)) return;
		if(endsWith(file,".jpg",".png",".jpeg")){
			safeLoad(file,Texture.class);
			return;
		}
		if(endsWith(file,".tmx")){
			safeLoad(file,TiledMap.class);
			return;
		}
		if(endsWith(file,".fnt")){
			safeLoad(file,BitmapFont.class);
			return;
		}
		if(endsWith(file,".p",".particle")){
			safeLoad(file,ParticleEffect.class);
			return;
		}
		// the images folder is scanned twice (as Texture, then as TiledMap for the .tmx maps): any other file there (.webp, .gif...)
		// was queued as a Texture by the first pass and as a TiledMap by the second, which crashed ("already in preload queue")
		if(Type==TiledMap.class) return;
		if(Type!=null){
			safeLoad(file,Type);
			return;
		}
	}
	
	/**
	 * Queues a file unless it is already queued or loaded. A file the AssetManager refuses (queued before as another type...) is
	 * skipped with a note in the game log instead of closing the app.
	 */
	private void safeLoad(String file, Class<?> type){
		try {
			if(isLoaded(file) || contains(file)) return;
			load(file,type);
		} catch(Throwable t){
			try { GameLog.write("assets", "skipped " + file + " (" + type.getSimpleName() + "): " + t + "\n"); } catch(Throwable ignored){}
		}
	}

	public static boolean endsWith(String string,String... with){
		for(String s:with)
			if(string.toLowerCase().endsWith(s.toLowerCase()))
				return true;
		return false;
	}
	
	public void load(File dir,Class<?> Type) {
		if(dir.isFile() && !contains(dir.getAbsolutePath())){
			if(NinePatchLoader.is9(dir.getName())) return;
			load(dir.getAbsolutePath(),Type);
			return;
		}
		if (!dir.exists() || dir.isFile()) return;
		
		File[] listFiles = dir.listFiles();
		if (listFiles == null || listFiles.length <= 0) return;
		
		for (File file:listFiles) {
			if(file.isDirectory())
				load(file,Type);
			else loadFile(file.getAbsolutePath(),Type);
		}
	}
	
	public interface AssetsLoadListener {
		public void onLoad();
	}
}