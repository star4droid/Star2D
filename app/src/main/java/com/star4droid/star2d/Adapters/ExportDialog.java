package com.star4droid.star2d.Adapters;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import com.star4droid.star2d.Helpers.ExportThread;
import com.star4droid.star2d.Helpers.FileUtil;
import com.star4droid.star2d.Helpers.ManifestValues;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.FilePickerDialog;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;
import java.io.File;

/** Export dialog: game icon, identity fields, orientation and options. Built in code, portrait and landscape. */
public class ExportDialog {
	public static ImageView icon;
	public static int RECIEVE_ICON=109;
	public static String imgPath="";

	private static String t(String k, String d){ return Tr.t(k, d); }

	/** Asks where to save the APK (the system file picker), from the result of the export; null = cancelled. */
	public interface TargetPicker {
		void pick(String fileName, java.util.function.Consumer<Uri> onPicked);
	}

	public static void showFor(final Context context,final String project,Uri savePath){
		showFor(context,project,savePath,null);
	}

	/** savePath null: the APK stays in the app's folder; the result offers Install and Save to phone ({@code picker}). */
	public static void showFor(final Context context,final String project,final Uri savePath,final TargetPicker picker){
		Tr.init(context);
		final AlertDialog dialog = new AlertDialog.Builder(context).create();
		final boolean land = Ui.isLandscape(context);
		LinearLayout root = buildView(context,project,savePath,picker,land,true,dialog::dismiss,null);
		root.setBackground(Ui.rounded(Ui.SURFACE,Ui.dp(context,16)));
		dialog.setView(root);
		dialog.show(); com.star4droid.star2d.ui.Ui.fitDialog(dialog);
		Window w = dialog.getWindow();
		if(w!=null){
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
			android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
			int width = land ? Math.min(dm.widthPixels-Ui.dp(context,48),Ui.dp(context,640)) : dm.widthPixels-Ui.dp(context,24);
			w.setLayout(width,ViewGroup.LayoutParams.WRAP_CONTENT);
			w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
			// body may need to scroll: cap the dialog height
			ViewGroup.LayoutParams rp = root.getLayoutParams();
			if(rp!=null){ rp.height = Math.min(dm.heightPixels-Ui.dp(context,40),Ui.dp(context,land?420:620)); root.setLayoutParams(rp); }
		}
	}

	/**
	 * The export form (shared by the projects list dialog and the editor's Export panel, so a change shows in both):
	 * icon, identity fields, orientation, options and the Export / Cancel buttons.
	 * {@code sideBySide}: icon card beside the fields (wide space); {@code withHeader}: title row on top;
	 * {@code close}: run by Cancel and when the export starts; {@code beforeExport} (may be null) gets the export to run once it
	 * is ready (the editor saves the open scene first).
	 */
	public static LinearLayout buildView(final Context context,final String project,final Uri savePath,final TargetPicker picker,
			final boolean sideBySide,final boolean withHeader,final Runnable close,final java.util.function.Consumer<Runnable> beforeExport){
		Tr.init(context);
		final SharedPreferences sh = context.getSharedPreferences("export",Context.MODE_PRIVATE);
		final boolean land = sideBySide;
		imgPath = currentIcon(project);

		// ---- header
		LinearLayout header = Ui.row(context);
		header.setPadding(Ui.dp(context,18),Ui.dp(context,14),Ui.dp(context,14),Ui.dp(context,12));
		header.setBackgroundColor(Ui.SURFACE_2);
		ImageView hi = Ui.smallIcon(context, R.drawable.ic_s2_export, Ui.ACCENT, 26);
		header.addView(hi);
		LinearLayout ht = Ui.column(context);
		ht.setPadding(Ui.dp(context,12),0,0,0);
		ht.addView(Ui.title(context,t("export_title","Export the game as APK")));
		TextView sub = Ui.text(context,new File(project).getName(),12.5f,Ui.TEXT_3);
		sub.setSingleLine(true);
		ht.addView(sub);
		header.addView(ht,Ui.weight(1));

		// ---- fields
		final EditText name = field(context,"My Game",InputType.TYPE_CLASS_TEXT);
		final EditText pkg = field(context,"com.project.MyGame",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		final EditText version = field(context,"1",InputType.TYPE_CLASS_NUMBER);
		final EditText versionName = field(context,"1.0",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		restoreField(sh,project,R.id.name,name,false);
		restoreField(sh,project,R.id.package_name,pkg,false);
		restoreField(sh,project,R.id.version,version,true);
		restoreField(sh,project,R.id.version_name,versionName,false);

		// ---- icon card
		LinearLayout iconCard = Ui.column(context);
		iconCard.setGravity(Gravity.CENTER_HORIZONTAL);
		iconCard.setPadding(Ui.dp(context,14),Ui.dp(context,14),Ui.dp(context,14),Ui.dp(context,14));
		iconCard.setBackground(Ui.rounded(Ui.SURFACE_2,Ui.dp(context,14),Ui.BORDER,Ui.dp(context,1)));
		FrameLayout iconFrame = new FrameLayout(context);
		icon = new ImageView(context);
		icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
		icon.setBackground(Ui.rounded(0xFF121417,Ui.dp(context,18)));
		icon.setClipToOutline(true);
		icon.setOutlineProvider(new android.view.ViewOutlineProvider(){
			@Override public void getOutline(View v, android.graphics.Outline o){ o.setRoundRect(0,0,v.getWidth(),v.getHeight(),Ui.dp(context,18)); }
		});
		iconFrame.addView(icon,new FrameLayout.LayoutParams(Ui.dp(context,84),Ui.dp(context,84)));
		ImageView badge = Ui.smallIcon(context,R.drawable.ic_s2_edit,Color.WHITE,14);
		badge.setBackground(Ui.rounded(Ui.ACCENT,Ui.dp(context,12)));
		badge.setPadding(Ui.dp(context,5),Ui.dp(context,5),Ui.dp(context,5),Ui.dp(context,5));
		FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Ui.dp(context,24),Ui.dp(context,24),Gravity.BOTTOM|Gravity.END);
		iconFrame.addView(badge,blp);
		iconCard.addView(iconFrame,new LinearLayout.LayoutParams(Ui.dp(context,84),Ui.dp(context,84)));
		TextView iconLabel = Ui.text(context,t("export_icon_change","Change the game icon"),13.5f,Ui.TEXT);
		iconLabel.setGravity(Gravity.CENTER);
		iconLabel.setPadding(0,Ui.dp(context,10),0,0);
		iconCard.addView(iconLabel);
		TextView iconHint = Ui.text(context,t("export_icon_hint","Square picture from the project or the phone"),11.5f,Ui.TEXT_3);
		iconHint.setGravity(Gravity.CENTER);
		iconCard.addView(iconHint);
		showIcon(project);
		// the icon comes from the project's images or from the phone (a picture in the gallery / files)
		iconCard.setOnClickListener(v->new com.star4droid.star2d.ui.IconMenu(context)
				.add(R.drawable.ic_s2_folder,t("export_icon_from_project","Choose from the project"),()->FilePickerDialog.show(context,t("export_icon_pick","Choose the icon"),project+"/images",new String[]{"jpg","png","jpeg"},true,(file,rel)->setIcon(project,file)))
				.add(R.drawable.ic_s2_image,t("export_icon_from_phone","Choose from the phone"),()->com.star4droid.star2d.ui.PickImageActivity.pick(context,file->setIcon(project,file)))
				.show(iconFrame));

		// ---- orientation (two choices)
		boolean portraitSaved = sh.getBoolean(project+"or",false);
		final boolean[] portrait = {portraitSaved};
		final LinearLayout seg = Ui.row(context);
		final TextView landBtn = segment(context,t("export_landscape","Landscape"));
		final TextView portBtn = segment(context,t("export_portrait","Portrait"));
		seg.addView(landBtn,Ui.weight(1));
		seg.addView(portBtn,Ui.weight(1));
		seg.setBackground(Ui.rounded(0xFF121417,Ui.dp(context,10),Ui.BORDER,Ui.dp(context,1)));
		seg.setPadding(Ui.dp(context,3),Ui.dp(context,3),Ui.dp(context,3),Ui.dp(context,3));
		final Runnable paintSeg = () -> { mark(context,landBtn,!portrait[0]); mark(context,portBtn,portrait[0]); };
		landBtn.setOnClickListener(v->{ portrait[0]=false; paintSeg.run(); });
		portBtn.setOnClickListener(v->{ portrait[0]=true; paintSeg.run(); });
		paintSeg.run();

		// ---- options
		final SwitchCompat merge = new SwitchCompat(context);
		merge.setChecked(sh.getBoolean(project+"-merge",false));
		final SwitchCompat arm = new SwitchCompat(context);
		arm.setChecked(sh.getBoolean(project+"-arm",false));
		View mergeRow = option(context,R.drawable.ic_s2_grid,t("export_merge_tilesets","Merge images into tilesets (smaller, faster)"),t("export_merge_desc","Packs small pictures into a few pages: faster loading"),merge);
		View armRow = option(context,R.drawable.ic_s2_gamepad,t("export_arm_only","Phones only (ARM): smaller APK, no emulator libraries"),t("export_arm_desc","Leaves out the PC / emulator libraries"),arm);

		// permissions: a row that opens the permissions picker (saved with the project)
		final TextView[] permDesc = new TextView[1];
		final Runnable paintPerm = () -> {
			int n = com.star4droid.star2d.Helpers.ExportPermissions.load(project).size();
			permDesc[0].setText(n == 0 ? t("export_perm_none","Only the default ones (internet, vibration, storage)")
				: String.format(java.util.Locale.ROOT, t("export_perm_n","%d extra permissions"), n));
		};
		View permRow = navOption(context,R.drawable.ic_s2_shield,t("export_permissions","Permissions"),permDesc,
			v->com.star4droid.star2d.ui.export.PermissionsDialog.show(context,project,perms->paintPerm.run()));
		paintPerm.run();

		// ads: a row that opens the project's ads settings (ads.json)
		final TextView[] adsDesc = new TextView[1];
		final Runnable paintAds = () -> adsDesc[0].setText(com.star4droid.star2d.ui.export.AdsSettingsDialog.summary(
			com.star4droid.star2d.ui.export.AdsSettingsDialog.load(project)));
		View adsRow = navOption(context,R.drawable.ic_s2_market,t("ads_title","Ads"),adsDesc,
			v->com.star4droid.star2d.ui.export.AdsSettingsDialog.show(context,project,cfg->paintAds.run()));
		paintAds.run();

		LinearLayout form = Ui.column(context);
		form.addView(label(context,t("export_game_name","Game name")));
		form.addView(name,Ui.matchWrap());
		form.addView(label(context,t("export_package","Package name")));
		form.addView(pkg,Ui.matchWrap());
		form.addView(packageHint(context,pkg),Ui.matchWrap());
		LinearLayout vr = Ui.row(context);
		LinearLayout v1 = Ui.column(context), v2 = Ui.column(context);
		v1.addView(label(context,t("export_version_code","Version code")));
		v1.addView(version,Ui.matchWrap());
		v2.addView(label(context,t("export_version_name","Version name")));
		v2.addView(versionName,Ui.matchWrap());
		LinearLayout.LayoutParams l1 = Ui.weight(1), l2 = Ui.weight(1);
		l1.setMarginEnd(Ui.dp(context,6)); l2.setMarginStart(Ui.dp(context,6));
		vr.addView(v1,l1); vr.addView(v2,l2);
		form.addView(vr,Ui.matchWrap());
		form.addView(label(context,t("export_orientation","Screen orientation")));
		form.addView(seg,Ui.matchWrap());
		form.addView(label(context,t("export_options","Options")));
		form.addView(mergeRow,Ui.matchWrap());
		form.addView(armRow,Ui.matchWrap());
		form.addView(permRow,Ui.matchWrap());
		form.addView(adsRow,Ui.matchWrap());

		LinearLayout body = new LinearLayout(context);
		body.setPadding(Ui.dp(context,16),Ui.dp(context,8),Ui.dp(context,16),Ui.dp(context,12));
		if(land){
			body.setOrientation(LinearLayout.HORIZONTAL);
			LinearLayout left = Ui.column(context);
			left.addView(iconCard,Ui.matchWrap());
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(context,190),ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.topMargin = Ui.dp(context,14); lp.setMarginEnd(Ui.dp(context,16));
			body.addView(left,lp);
			body.addView(form,Ui.weight(1));
		} else {
			body.setOrientation(LinearLayout.VERTICAL);
			LinearLayout.LayoutParams lp = Ui.matchWrap();
			lp.topMargin = Ui.dp(context,8);
			body.addView(iconCard,lp);
			body.addView(form,Ui.matchWrap());
		}
		ScrollView scroll = new ScrollView(context);
		scroll.addView(body);

		// ---- footer
		LinearLayout footer = Ui.row(context);
		footer.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
		footer.setPadding(Ui.dp(context,14),Ui.dp(context,10),Ui.dp(context,14),Ui.dp(context,12));
		footer.setBackgroundColor(Ui.SURFACE_2);
		LinearLayout cancel = Ui.button(context,0,t("export_cancel","Cancel"),false,v->close.run());
		LinearLayout go = Ui.button(context,R.drawable.ic_s2_export,t("export_start","Export"),true,v->{
			String[] data = collect(context,project,portrait[0],version,versionName,pkg,name);
			if(data==null) return;
			// ads with wrong ids would export a game that shows no ads (or crashes at start without an app id)
			com.star4droid.template.ads.AdsConfig ads = com.star4droid.star2d.ui.export.AdsSettingsDialog.load(project);
			java.util.List<String> adsProblems = ads.problems();
			if(!adsProblems.isEmpty()){
				com.star4droid.star2d.ui.Dialogs.confirm(context,t("ads_title","Ads"),
					com.star4droid.star2d.ui.export.AdsSettingsDialog.problemsText(adsProblems),t("ads_fix","Fix ads settings"),
					()->com.star4droid.star2d.ui.export.AdsSettingsDialog.show(context,project,cfg->paintAds.run()));
				return;
			}
			sh.edit().putBoolean(project+"-arm",arm.isChecked()).putBoolean(project+"-merge",merge.isChecked()).apply();
			ExportThread.mergeTilesets = merge.isChecked();
			ExportThread.armOnly = arm.isChecked();
			final String iconPath = imgPath;
			final java.util.function.Consumer<Uri> start = target -> {
				final Runnable export = () -> new ExportThread(context,project,target,iconPath,data).setPicker(picker).start();
				close.run();
				// a short ad first (5 s countdown, never blocking: see ExportAdGate)
				if(context instanceof android.app.Activity) com.star4droid.star2d.ads.ExportAdGate.run((android.app.Activity)context,export);
				else export.run();
			};
			// the APK is made in the app's folder: Install right away, or "Save to phone" (the picker) from the result
			if(beforeExport!=null) beforeExport.accept(()->start.accept(savePath));
			else start.accept(savePath);
		});
		LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,Ui.dp(context,42));
		gp.setMarginStart(Ui.dp(context,10));
		footer.addView(cancel,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,Ui.dp(context,42)));
		footer.addView(go,gp);

		LinearLayout root = Ui.column(context);
		if(withHeader) root.addView(header,Ui.matchWrap());
		root.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
		root.addView(footer,Ui.matchWrap());
		return root;
	}

	/** Copies the picture into the project's icon folder (the only file there), the export uses it. */
	private static void setIcon(String project,File file){
		try {
			File dir = new File(project+"/icon");
			dir.mkdirs();
			String n = file.getName().toLowerCase();
			String ext = n.endsWith(".jpg")||n.endsWith(".jpeg") ? ".jpg" : ".png";
			File tmp = new File(dir,"icon_new"+ext);
			FileUtil.copyFile(file.getAbsolutePath(),tmp.getAbsolutePath());
			File[] old = dir.listFiles();
			if(old!=null) for(File o:old) if(!o.equals(tmp)) o.delete();
			File dst = new File(dir,"icon"+ext);
			if(!tmp.renameTo(dst)) dst = tmp;
			imgPath = dst.getAbsolutePath();
			showIcon(project);
		} catch(Throwable e){
			if(icon!=null) com.star4droid.star2d.ui.Ui.toast(icon.getContext(),String.valueOf(e.getMessage()));
		}
	}

	private static String currentIcon(String project){
		File[] files = new File(project+"/icon/").listFiles();
		if(files!=null) for(File f:files){
			String n = f.getName().toLowerCase();
			if(n.endsWith(".png")||n.endsWith(".jpg")||n.endsWith(".jpeg")) return f.getAbsolutePath();
		}
		return "";
	}

	private static void showIcon(String project){
		if(icon==null) return;
		String p = currentIcon(project);
		if(!p.isEmpty()) FilePickerDialog.thumb(icon,new File(p),Ui.dp(icon.getContext(),84));
		else icon.setImageResource(R.drawable.icon);
	}

	private static EditText field(Context c,String def,int type){
		EditText e = Ui.input(c,def,"");
		e.setInputType(type);
		e.setTextSize(15);
		e.setPadding(Ui.dp(c,12),Ui.dp(c,10),Ui.dp(c,12),Ui.dp(c,10));
		return e;
	}

	/** What is wrong with a package name, or null when Android takes it. */
	private static String packageProblem(String s){
		switch(ManifestValues.problem(s)){
			case ManifestValues.OK: return null;
			case ManifestValues.NO_DOT: return t("export_pkg_no_dot","It needs at least two parts with a dot between them, like com.project.MyGame");
			case ManifestValues.EMPTY_PART: return t("export_pkg_empty_part","A part is empty: there must be a name before and after each dot");
			case ManifestValues.STARTS_WRONG: return t("export_pkg_starts_wrong","Each part must start with an English letter, not with a digit or _");
			case ManifestValues.TOO_LONG: return t("export_pkg_too_long","The package name is too long");
			default: return t("export_pkg_bad_char","Only English letters, digits, _ and dots can be used");
		}
	}

	/** Under the package name: tells while typing why Android would refuse the APK, and offers a name that works. */
	private static View packageHint(Context c,EditText pkg){
		LinearLayout box = Ui.column(c);
		box.setPadding(Ui.dp(c,2),Ui.dp(c,6),Ui.dp(c,2),0);
		TextView why = Ui.text(c,"",12.5f,Ui.DANGER);
		TextView use = Ui.text(c,"",13.5f,Ui.ACCENT_TEXT);
		use.setTypeface(Typeface.DEFAULT_BOLD);
		use.setGravity(Gravity.CENTER_VERTICAL);
		use.setMinHeight(Ui.dp(c,44));
		use.setPadding(Ui.dp(c,12),Ui.dp(c,8),Ui.dp(c,12),Ui.dp(c,8));
		use.setBackground(Ui.rounded(Ui.ACCENT_SOFT,Ui.dp(c,10)));
		LinearLayout.LayoutParams lp = Ui.matchWrap();
		lp.topMargin = Ui.dp(c,6);
		box.addView(why);
		box.addView(use,lp);
		final Runnable paint = () -> {
			String s = pkg.getText().toString().trim();
			String problem = s.isEmpty() ? null : packageProblem(s);
			box.setVisibility(problem == null ? View.GONE : View.VISIBLE);
			if(problem == null) return;
			why.setText(problem);
			// the name reads left to right inside an Arabic line too
			use.setText(t("export_pkg_use","Use")+" \u2066"+ManifestValues.suggest(s)+"\u2069");
		};
		use.setOnClickListener(v->{
			String s = ManifestValues.suggest(pkg.getText().toString());
			pkg.setError(null);
			pkg.setText(s);
			pkg.setSelection(s.length());
		});
		pkg.addTextChangedListener(new android.text.TextWatcher(){
			@Override public void beforeTextChanged(CharSequence s,int a,int b,int d){}
			@Override public void onTextChanged(CharSequence s,int a,int b,int d){}
			@Override public void afterTextChanged(android.text.Editable e){ paint.run(); }
		});
		paint.run();
		return box;
	}

	private static TextView label(Context c,String s){
		TextView t = Ui.text(c,s,12.5f,Ui.TEXT_2);
		t.setTypeface(Typeface.DEFAULT_BOLD);
		t.setPadding(Ui.dp(c,2),Ui.dp(c,12),Ui.dp(c,2),Ui.dp(c,5));
		return t;
	}

	private static TextView segment(Context c,String s){
		TextView t = Ui.text(c,s,14,Ui.TEXT_2);
		t.setGravity(Gravity.CENTER);
		t.setMinHeight(Ui.dp(c,38));
		t.setClickable(true);
		return t;
	}

	private static void mark(Context c,TextView t,boolean on){
		t.setBackground(on?Ui.rounded(Ui.ACCENT,Ui.dp(c,8)):null);
		t.setTextColor(on?Color.WHITE:Ui.TEXT_2);
		t.setTypeface(on?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
	}

	private static View option(Context c,int ic,String title,String desc,final SwitchCompat sw){
		LinearLayout row = Ui.row(c);
		row.setPadding(Ui.dp(c,12),Ui.dp(c,10),Ui.dp(c,10),Ui.dp(c,10));
		row.setBackground(Ui.rounded(Ui.SURFACE_2,Ui.dp(c,12),Ui.BORDER,Ui.dp(c,1)));
		row.addView(Ui.smallIcon(c,ic,Ui.ACCENT,22));
		LinearLayout tx = Ui.column(c);
		tx.setPadding(Ui.dp(c,12),0,Ui.dp(c,8),0);
		TextView a = Ui.text(c,title,14,Ui.TEXT);
		TextView b = Ui.text(c,desc,12,Ui.TEXT_3);
		tx.addView(a); tx.addView(b);
		row.addView(tx,Ui.weight(1));
		row.addView(sw);
		row.setClickable(true);
		row.setOnClickListener(v->sw.toggle());
		LinearLayout.LayoutParams lp = Ui.matchWrap();
		lp.bottomMargin = Ui.dp(c,8);
		row.setLayoutParams(lp);
		return row;
	}

	/** A row that opens another dialog (icon, title, a line that tells the current choice, chevron). */
	private static View navOption(Context c,int ic,String title,TextView[] descOut,View.OnClickListener l){
		LinearLayout row = Ui.row(c);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(Ui.dp(c,12),Ui.dp(c,10),Ui.dp(c,10),Ui.dp(c,10));
		android.graphics.drawable.Drawable bg = Ui.rounded(Ui.SURFACE_2,Ui.dp(c,12),Ui.BORDER,Ui.dp(c,1));
		row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),bg,null));
		row.addView(Ui.smallIcon(c,ic,Ui.ACCENT,22));
		LinearLayout tx = Ui.column(c);
		tx.setPadding(Ui.dp(c,12),0,Ui.dp(c,8),0);
		TextView a = Ui.text(c,title,14,Ui.TEXT);
		descOut[0] = Ui.text(c,"",12,Ui.TEXT_3);
		tx.addView(a); tx.addView(descOut[0]);
		row.addView(tx,Ui.weight(1));
		ImageView ch = Ui.smallIcon(c,R.drawable.ic_s2_chevron_right,Ui.TEXT_3,20);
		row.addView(ch);
		row.setClickable(true);
		row.setOnClickListener(l);
		LinearLayout.LayoutParams lp = Ui.matchWrap();
		lp.bottomMargin = Ui.dp(c,8);
		row.setLayoutParams(lp);
		return row;
	}

	private static void restoreField(SharedPreferences sh,String project,int id,EditText e,boolean number){
		String s = sh.getString(project+id,"");
		if(s.isEmpty()) return;
		try { e.setText(number?(com.star4droid.star2d.Utils.getInt(s)+""):s); } catch(Exception ex){}
	}

	/** [version, versionName, package, name, orientation] or null (an empty field is marked). */
	private static String[] collect(Context context,String project,boolean portrait,EditText version,EditText versionName,EditText pkg,EditText name){
		EditText[] f = {version,versionName,pkg,name};
		int[] ids = {R.id.version,R.id.version_name,R.id.package_name,R.id.name};
		String[] out = new String[5];
		SharedPreferences.Editor ed = context.getSharedPreferences("export",Context.MODE_PRIVATE).edit();
		boolean ok = true;
		for(int i=0;i<4;i++){
			out[i] = f[i].getText().toString().trim();
			if(out[i].isEmpty()){
				f[i].setError(t("export_enter_value","Enter a value"));
				ok = false;
			} else ed.putString(project+ids[i],out[i]);
		}
		// Android can't open an APK with a wrong package name: stop here, not after the export
		String wrong = out[2].isEmpty() ? null : packageProblem(out[2]);
		if(wrong != null){
			pkg.setError(wrong);
			pkg.requestFocus();
			ok = false;
		}
		if(!ok) return null;
		ed.putBoolean(project+"or",portrait);
		if(FileUtil.isExistFile(imgPath)) ed.putString(project+"-image",imgPath);
		ed.commit();
		out[4] = portrait?"1":"0";
		return out;
	}
}
