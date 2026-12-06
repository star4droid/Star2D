package com.star4droid.star2d.docs;

import android.content.Context;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.ResetCommand;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ProgressMonitor;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;

import java.io.File;
import java.util.Collection;

/**
 * The Star3D documentation site (github.com/star4droid/Star3D-Docs), kept as a git clone in the app's own folder
 * (Android/data/<app>/files/docs/Star3D-Docs). Public repository: no sign-in. Network work runs off the main thread.
 */
public class DocsRepo {
	public static final String URL = "https://github.com/star4droid/Star3D-Docs.git";
	public static final String BRANCH = "main";

	public interface Progress {
		void step(String task, int percent);
	}

	public static File dir(Context c) {
		File base = c.getExternalFilesDir("docs");
		if (base == null) base = new File(c.getFilesDir(), "docs");
		return new File(base, "Star3D-Docs");
	}

	public static File index(Context c) {
		return new File(dir(c), "index.html");
	}

	public static boolean installed(Context c) {
		return index(c).isFile() && new File(dir(c), ".git").isDirectory();
	}

	/** The commit shown now, or null. */
	public static String localHead(Context c) {
		com.star4droid.star2d.git.ProjectGit.prepare(c);
		try (Git g = Git.open(dir(c))) {
			ObjectId id = g.getRepository().resolve("HEAD");
			return id == null ? null : id.getName();
		} catch (Throwable t) {
			return null;
		}
	}

	/** The newest commit on GitHub (network). */
	public static String remoteHead() throws Exception {
		Collection<Ref> refs = Git.lsRemoteRepository().setRemote(URL).setHeads(true).call();
		for (Ref r : refs) if (r.getName().equals("refs/heads/" + BRANCH)) return r.getObjectId().getName();
		for (Ref r : refs) return r.getObjectId().getName();
		return null;
	}

	/** True when GitHub has a newer version than the one on the phone (network). */
	public static boolean updateAvailable(Context c) throws Exception {
		com.star4droid.star2d.git.ProjectGit.prepare(c);
		String remote = remoteHead();
		return remote != null && !remote.equals(localHead(c));
	}

	/** Downloads the docs the first time, or brings them to the newest version (network). */
	public static void download(Context c, Progress p) throws Exception {
		com.star4droid.star2d.git.ProjectGit.prepare(c);
		File d = dir(c);
		ProgressMonitor mon = monitor(p);
		if (new File(d, ".git").isDirectory()) {
			try (Git g = Git.open(d)) {
				g.fetch().setRemote("origin").setProgressMonitor(mon).call();
				Repository r = g.getRepository();
				String target = r.findRef("refs/remotes/origin/" + BRANCH) != null ? "origin/" + BRANCH : "FETCH_HEAD";
				g.reset().setMode(ResetCommand.ResetType.HARD).setRef(target).call();
				g.clean().setCleanDirectories(true).setForce(true).call();
				return;
			} catch (Throwable broken) {
				deleteTree(d); // a broken clone: start again
			}
		}
		File tmp = new File(d.getParentFile(), d.getName() + ".part");
		deleteTree(tmp);
		tmp.getParentFile().mkdirs();
		try (Git g = Git.cloneRepository().setURI(URL).setDirectory(tmp).setBranch(BRANCH).setProgressMonitor(mon).call()) {
			// a full clone only replaces the old copy once it is complete
		}
		deleteTree(d);
		if (!tmp.renameTo(d)) throw new java.io.IOException("Could not move the documentation into place");
	}

	private static ProgressMonitor monitor(Progress p) {
		return new ProgressMonitor() {
			String task = "";
			int total, done;

			public void start(int totalTasks) {}

			public void beginTask(String title, int totalWork) {
				task = title;
				total = totalWork;
				done = 0;
				if (p != null) p.step(task, -1);
			}

			public void update(int completed) {
				done += completed;
				if (p != null && total > 0) p.step(task, Math.min(100, done * 100 / total));
			}

			public void endTask() {}

			public boolean isCancelled() { return false; }
		};
	}

	static void deleteTree(File f) {
		if (f == null || !f.exists()) return;
		File[] kids = f.listFiles();
		if (kids != null) for (File k : kids) deleteTree(k);
		//noinspection ResultOfMethodCallIgnored
		f.delete();
	}
}
