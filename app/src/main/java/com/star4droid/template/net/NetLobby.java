package com.star4droid.template.net;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.kotcrab.vis.ui.VisUI;
import com.kotcrab.vis.ui.widget.VisLabel;
import com.kotcrab.vis.ui.widget.VisScrollPane;
import com.kotcrab.vis.ui.widget.VisTable;
import com.kotcrab.vis.ui.widget.VisTextButton;
import com.kotcrab.vis.ui.widget.VisTextField;
import com.kotcrab.vis.ui.widget.VisWindow;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.GameStrings;

/**
 * Ready-made lobby window (NETWORK element "Lobby", or the block "show lobby"): your name, Host / Search, the rooms found
 * (tap one to join), the players of the room, Start (host: opens the NETWORK element's Game Scene for everyone) and Leave.
 * Texts can be translated with the game translations (keys net_lobby, net_host, net_search, net_start, net_leave ...).
 */
final class NetLobby {
	private NetLobby() {
	}

	private static VisWindow win;
	private static StageImp owner;
	private static VisLabel status;
	private static VisTable rooms, players;
	private static VisTextButton hostBtn, searchBtn, startBtn, leaveBtn;
	private static VisTextField name;
	private static StageImp pendingStage;
	private static boolean dirty;
	private static float searchTimer;
	private static String error = "";
	private static Image dim;
	private static Texture panelTex;
	private static TextButton.TextButtonStyle primary, secondary, row;
	private static Label.LabelStyle titleStyle, mutedStyle;
	private static float dotsTime;
	/** Rows already shown: only new rooms / players fade in when the lists are rebuilt. */
	private static int shownRooms, shownPlayers;

	// colors of the lobby (dark panel, blue accent)
	private static final Color PANEL = new Color(0x1A1D22F7), SURFACE = new Color(0x262B33FF), SURFACE_DOWN = new Color(0x323944FF),
			ACCENT = new Color(0x3D8BFFFF), ACCENT_DOWN = new Color(0x2A6BD6FF), DISABLED = new Color(0x2A2E35FF),
			TEXT = new Color(0xF2F4F7FF), MUTED = new Color(0x9AA3AFFF);

	/** A white rounded rectangle as a nine-patch; tinted per use. */
	private static NinePatchDrawable rounded(Color c) {
		if (panelTex == null) {
			int r = 18, size = r * 2 + 4;
			Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
			pm.setColor(Color.WHITE);
			pm.fillCircle(r, r, r);
			pm.fillCircle(size - r - 1, r, r);
			pm.fillCircle(r, size - r - 1, r);
			pm.fillCircle(size - r - 1, size - r - 1, r);
			pm.fillRectangle(r, 0, size - 2 * r, size);
			pm.fillRectangle(0, r, size, size - 2 * r);
			// managed: the picture comes back by itself after the game was in the background (GL context lost)
			panelTex = new Texture(new com.badlogic.gdx.graphics.glutils.PixmapTextureData(pm, null, false, false, true));
			panelTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		}
		NinePatchDrawable d = new NinePatchDrawable(new NinePatch(panelTex, 19, 19, 19, 19));
		return d.tint(c);
	}

	private static void makeStyles() {
		BitmapFont font = VisUI.getSkin().getFont("default-font");
		primary = new TextButton.TextButtonStyle(rounded(ACCENT), rounded(ACCENT_DOWN), null, font);
		primary.disabled = rounded(DISABLED);
		primary.fontColor = Color.WHITE;
		primary.disabledFontColor = MUTED;
		secondary = new TextButton.TextButtonStyle(rounded(SURFACE), rounded(SURFACE_DOWN), null, font);
		secondary.disabled = rounded(DISABLED);
		secondary.fontColor = TEXT;
		secondary.disabledFontColor = MUTED;
		row = new TextButton.TextButtonStyle(rounded(SURFACE), rounded(ACCENT_DOWN), null, font);
		row.fontColor = TEXT;
		titleStyle = new Label.LabelStyle(font, TEXT);
		mutedStyle = new Label.LabelStyle(font, MUTED);
	}

	/** Grows in with a soft overshoot. */
	private static void popIn(Actor a, float delay) {
		a.getColor().a = 0f;
		a.addAction(Actions.sequence(Actions.delay(delay), Actions.fadeIn(0.22f, Interpolation.fade)));
	}

	private static String t(String key, String def) {
		try {
			if (GameStrings.has(key)) return GameStrings.tr(key);
		} catch (Throwable ignored) {
		}
		return def;
	}

	/** Shows it once the scene runs (from the NETWORK element while the scene is created). */
	static void showLater(StageImp st) {
		pendingStage = st;
	}

	static void show(StageImp st) {
		if (st == null) return;
		st = st.activeStage();
		if (!VisUI.isLoaded()) VisUI.load(VisUI.SkinScale.X2);
		close();
		owner = st;
		Stage ui = st.getUiStage();
		makeStyles();
		// the game behind goes darker
		dim = new Image(rounded(new Color(0, 0, 0, 0.6f)));
		dim.setSize(ui.getWidth() + 80, ui.getHeight() + 80);
		dim.setPosition(-40, -40);
		dim.getColor().a = 0f;
		dim.addAction(Actions.fadeIn(0.25f));
		dim.setTouchable(Touchable.enabled);
		ui.addActor(dim);
		final VisWindow w = new VisWindow(t("net_lobby", "Multiplayer"));
		win = w;
		w.setModal(true);
		w.setMovable(false);
		w.setBackground(rounded(PANEL));
		w.getTitleLabel().setStyle(titleStyle);
		w.getTitleLabel().setFontScale(1.15f);
		w.getTitleTable().padTop(22).padLeft(18);
		w.pad(56, 18, 18, 18);
		w.defaults().pad(6);
		name = new VisTextField(Net.myName());
		name.setMessageText(t("net_name", "Your name"));
		w.add(new VisLabel(t("net_name", "Your name"))).left();
		w.add(name).growX().colspan(2).row();
		hostBtn = new VisTextButton(t("net_host", "Host a game"));
		searchBtn = new VisTextButton(t("net_search", "Search"));
		hostBtn.setStyle(primary);
		searchBtn.setStyle(secondary);
		w.add(hostBtn).growX().height(52);
		w.add(searchBtn).growX().height(52).colspan(2).row();
		w.add(new Label(t("net_rooms", "Rooms on this network"), mutedStyle)).left().padTop(12).colspan(3).row();
		rooms = new VisTable();
		rooms.top();
		VisScrollPane rs = new VisScrollPane(rooms);
		rs.setFadeScrollBars(false);
		w.add(rs).grow().colspan(3).height(ui.getHeight() * 0.22f).row();
		w.add(new Label(t("net_players", "Players"), mutedStyle)).left().padTop(8).colspan(3).row();
		players = new VisTable();
		players.top();
		VisScrollPane ps = new VisScrollPane(players);
		w.add(ps).grow().colspan(3).height(ui.getHeight() * 0.18f).row();
		status = new VisLabel("");
		status.setWrap(true);
		status.setAlignment(Align.center);
		w.add(status).growX().colspan(3).row();
		startBtn = new VisTextButton(t("net_start", "Start"));
		leaveBtn = new VisTextButton(t("net_leave", "Leave"));
		startBtn.setStyle(primary);
		leaveBtn.setStyle(secondary);
		w.add(startBtn).growX().height(52).colspan(2);
		w.add(leaveBtn).growX().height(52).row();
		hostBtn.addListener(new ChangeListener() {
			public void changed(ChangeEvent e, Actor a) {
				applyName();
				error = "";
				Net.host();
				dirty = true;
			}
		});
		searchBtn.addListener(new ChangeListener() {
			public void changed(ChangeEvent e, Actor a) {
				applyName();
				error = "";
				Net.findGames();
				dirty = true;
			}
		});
		startBtn.addListener(new ChangeListener() {
			public void changed(ChangeEvent e, Actor a) {
				if (Net.isHost()) Net.startForAll(Net.S.cfg.gameScene);
			}
		});
		leaveBtn.addListener(new ChangeListener() {
			public void changed(ChangeEvent e, Actor a) {
				if (Net.isOnline()) Net.leave();
				dirty = true;
			}
		});
		float W = Math.min(ui.getWidth() * 0.92f, Math.max(560, ui.getWidth() * 0.6f));
		w.setSize(W, Math.min(ui.getHeight() * 0.94f, ui.getHeight() * 0.9f));
		w.setPosition((ui.getWidth() - w.getWidth()) / 2f, (ui.getHeight() - w.getHeight()) / 2f);
		ui.addActor(w);
		// the window grows in from the middle
		w.setTransform(true);
		w.setOrigin(w.getWidth() / 2f, w.getHeight() / 2f);
		w.setScale(0.9f);
		w.getColor().a = 0f;
		w.addAction(Actions.parallel(Actions.scaleTo(1f, 1f, 0.32f, Interpolation.swingOut), Actions.fadeIn(0.22f)));
		searchTimer = 0;
		shownRooms = 0;
		shownPlayers = 0;
		if (!Net.isOnline()) Net.findGames();
		dirty = true;
		rebuild();
	}

	private static void applyName() {
		if (name != null && !name.getText().trim().isEmpty()) Net.setPlayerName(name.getText().trim());
	}

	static void close() {
		pendingStage = null;
		if (win != null) {
			final Actor w = win;
			w.addAction(Actions.sequence(Actions.parallel(Actions.fadeOut(0.15f), Actions.scaleTo(0.94f, 0.94f, 0.15f)), Actions.removeActor()));
		}
		if (dim != null) dim.addAction(Actions.sequence(Actions.fadeOut(0.18f), Actions.removeActor()));
		dim = null;
		win = null;
		owner = null;
	}

	static void refresh() {
		dirty = true;
	}

	static void failed(String reason) {
		error = reason == null ? "" : reason;
		dirty = true;
	}

	/** Every frame (Net.update). */
	static void tick(StageImp st) {
		if (pendingStage != null && st != null && st.onCreateCalled()) {
			StageImp p = pendingStage;
			pendingStage = null;
			show(p);
		}
		if (win == null) return;
		if (st != null && owner != null && st != owner && st.activeStage() != owner) {
			close(); // another scene runs now
			return;
		}
		// keep looking for rooms while not in one
		if (!Net.isOnline()) {
			searchTimer += com.badlogic.gdx.Gdx.graphics.getDeltaTime();
			if (searchTimer > 3f && !Net.isSearching()) {
				searchTimer = 0;
				Net.findGames();
			}
		}
		if (dirty) rebuild();
		// "Searching..." breathes while it looks for rooms
		if (searching != null && Net.isSearching() && !Net.isOnline()) {
			dotsTime += com.badlogic.gdx.Gdx.graphics.getDeltaTime();
			int n = 1 + (int) (dotsTime * 3) % 3;
			searching.setText(t("net_searching", "Searching...").replace("...", "") + "...".substring(0, n));
			searching.getColor().a = 0.55f + 0.45f * (float) Math.abs(Math.sin(dotsTime * 2.4));
		}
	}

	private static Label searching;

	private static void rebuild() {
		if (win == null) return;
		dirty = false;
		boolean online = Net.isOnline(), host = Net.isHost();
		hostBtn.setDisabled(online);
		searchBtn.setDisabled(online);
		name.setDisabled(online);
		startBtn.setVisible(host);
		leaveBtn.setDisabled(!online);
		rooms.clearChildren();
		searching = null;
		if (!online) {
			if (Net.roomCount() == 0) {
				Label l = new Label(Net.isSearching() ? t("net_searching", "Searching...") : t("net_none", "No rooms yet"), mutedStyle);
				if (Net.isSearching()) searching = l;
				rooms.add(l).pad(10);
			}
			for (int i = 0; i < Net.roomCount(); i++) {
				final int idx = i;
				VisTextButton b = new VisTextButton(Net.roomName(i) + "   " + Net.roomPlayers(i) + "/" + Net.roomMax(i));
				b.setStyle(row);
				if (i >= shownRooms) popIn(b, 0.05f * (i - shownRooms));
				b.addListener(new ChangeListener() {
					public void changed(ChangeEvent e, Actor a) {
						applyName();
						error = "";
						Net.join(idx);
						status.setText(t("net_joining", "Joining..."));
					}
				});
				rooms.add(b).growX().height(50).pad(3).row();
			}
		} else rooms.add(new VisLabel(host ? t("net_hosting", "You host this room") + "  " + Net.myAddress() : t("net_joined", "In the room"))).pad(4);
		players.clearChildren();
		for (int i = 0; i < Net.playerCount() + 4 && Net.playerAt(i) != 0; i++) {
			int id = Net.playerAt(i);
			if (!Net.hasPlayer(id)) continue;
			String n = id + ". " + Net.playerName(id) + (id == Net.myId() ? "  (" + t("net_you", "you") + ")" : "") + (id == 1 ? "  ★" : "");
			Label pl = new Label(n, id == Net.myId() ? titleStyle : mutedStyle);
			if (i >= shownPlayers) popIn(pl, 0.04f * (i - shownPlayers));
			players.add(pl).left().pad(4).row();
		}
		shownRooms = online ? 0 : Net.roomCount();
		shownPlayers = players.getChildren().size;
		String st;
		if (!error.isEmpty()) st = error;
		else if (host) st = Net.playerCount() + " / " + Net.maxPlayers() + " · " + t("net_wait_start", "press Start when everyone is here");
		else if (online) st = t("net_wait_host", "Waiting for the host to start");
		else st = t("net_pick", "Host a game, or tap a room to join");
		status.setText(st);
	}
}
