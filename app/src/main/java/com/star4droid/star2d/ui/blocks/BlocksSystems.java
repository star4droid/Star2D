package com.star4droid.star2d.ui.blocks;

import com.star4droid.star2d.blocks.SceneDims;

/**
 * Blocks of the path finding (Navigation), timeline / tween (Timeline) and local multiplayer (Network) systems, for 2D and
 * 3D scenes. They call the static facades {@code com.star4droid.template.nav.Nav}, {@code ...anim.Anim} and
 * {@code ...net.Net}, fully qualified, Java 7 only (the event code compiles on the phone). Units: px in 2D scenes, meters
 * (x, z on the ground) in 3D scenes. Same {@link Blocks3D.Sink} as the 3D blocks (checked by tools/test_blocks3d.py).
 */
public final class BlocksSystems {
	private BlocksSystems() {
	}

	static final String N = "com.star4droid.template.nav.Nav.", A = "com.star4droid.template.anim.Anim.", NET = "com.star4droid.template.net.Net.";

	public static final String NAVIGATION = "Navigation", TIMELINE = "Timeline", NETWORK = "Network", GAME = "Game tools";

	public static final String[] PATH_MODES = {"ONCE", "LOOP", "PING_PONG"};
	/** Properties a timeline / tween can animate (2D, then 3D; "var:name" = an element variable). */
	public static final String[] ANIM_PROPS = {"x", "y", "rotation", "Scale X", "Scale Y", "Opacity", "Tint", "width", "height", "Visible", "Text", "image",
			"z", "Rotation X", "Rotation Y", "Rotation Z", "Scale Z", "Color", "var:"};
	public static final String[] EASES = {"linear", "smooth", "easeIn", "easeOut", "sine", "bounce", "elastic", "back", "fast", "step"};

	private static Blocks3D.Sink s;
	private static String cat;
	private static int col, dims;

	private static void cat(String name, int color, int d, String en, String ar) {
		cat = name;
		col = color;
		dims = d;
		s.category(name, color, en, ar);
	}

	private static int count(String fields) {
		return fields.trim().isEmpty() ? 0 : fields.trim().split(" ").length;
	}

	private static String f(int i) {
		return "(float)(%" + i + "$s)";
	}

	private static String i(int i) {
		return "(int)(%" + i + "$s)";
	}

	private static String str(int i) {
		return "String.valueOf(%" + i + "$s)";
	}

	private static String q(int i) {
		return "\"%" + i + "$s\"";
	}

	private static void st(String title, String fields, String defaults, String code, String en, String ar, String ie, String ia) {
		s.def(cat, col, title, fields, defaults, false, code + "\n%" + (count(fields) + 1) + "$s", dims, en, ar, ie, ia);
	}

	private static void cb(String title, String fields, String defaults, String cond, String en, String ar, String ie, String ia) {
		int n = count(fields);
		s.def(cat, col, title, fields, defaults, true, "if(" + cond + "){\n%" + (n + 1) + "$s\n} else {\n%" + (n + 2) + "$s\n}\n%" + (n + 3) + "$s", dims, en, ar, ie, ia);
	}

	private static void rp(String display, String template, char shape, String slots, String ar, String ie, String ia) {
		s.reporter(cat, display, template, shape, slots, dims, ar, ie, ia);
	}

	private static void fd(String name, String en, String ar) {
		s.field(name, en, ar);
	}

	public static synchronized void register(Blocks3D.Sink sink) {
		s = sink;
		int BOTH = SceneDims.BOTH;

		// ---------------------------------------------------------------- field names and value lists
		fd("grid", "grid", "الشبكة");
		fd("path", "path", "المسار");
		fd("from", "from", "من");
		fd("to", "to", "إلى");
		fd("target", "target", "الهدف");
		fd("speed", "speed", "السرعة");
		fd("x1", "from x", "من x");
		fd("y1", "from y", "من y");
		fd("x2", "to x", "إلى x");
		fd("y2", "to y", "إلى y");
		fd("cost", "slowness", "البطء");
		fd("obstacle", "obstacle", "العائق");
		fd("timeline", "timeline", "الخط الزمني");
		fd("prop", "property", "الخاصية");
		fd("value", "value", "القيمة");
		fd("seconds", "seconds", "ثوانٍ");
		fd("ease", "easing", "التسارع");
		fd("startDelay", "delay", "التأخير");
		fd("repeat", "repeat", "التكرار");
		fd("yoyo", "back and forth", "ذهاب وإياب");
		fd("room", "room", "الغرفة");
		fd("index", "number", "الرقم");
		fd("player", "player", "اللاعب");
		fd("message", "message", "الرسالة");
		fd("data", "data", "البيانات");
		fd("newName", "new name", "الاسم الجديد");
		s.choices("pathMode", PATH_MODES);
		s.choices("animProp", ANIM_PROPS);
		s.choices("ease", EASES);

		// ---------------------------------------------------------------- Navigation (path finding)
		cat(NAVIGATION, 0xFF00897B, BOTH, "Navigation (path finding)", "الملاحة (إيجاد المسار)");
		st("navGoTo", "body(Body) x y speed grid", "current|400|300|150|\"\"", N + "goTo(%1$s, %5$s, " + f(2) + ", " + f(3) + ", " + f(4) + ");",
				"Walk to point", "امشِ إلى نقطة",
				"Walks along the shortest way around the walls of the NavGrid (grid \"\" = the scene's grid). Then \"When path ends\".",
				"يمشي في أقصر طريق حول جدران شبكة المسارات (الشبكة \"\" = شبكة المشهد). ثم \"عند انتهاء المسار\".");
		st("navGoToElement", "body(Body) target(Body) speed grid", "current|current|150|\"\"", N + "goToElement(%1$s, %4$s, %2$s, " + f(3) + ");",
				"Walk to element", "امشِ إلى عنصر", "Walks to where another element is now (once). Use \"Chase on the grid\" to keep following it.",
				"يمشي إلى مكان عنصر آخر الآن (مرة واحدة). استخدم \"طارد على الشبكة\" ليتبعه باستمرار.");
		st("navFindPath", "grid from(Body) to(Body) path", "\"\"|current|current|way", N + "findPath(%1$s, %2$s, %3$s, %4$s);",
				"Find path between elements", "أوجد مساراً بين عنصرين",
				"Fills a path variable (type PathHolder) with the way from one element to another. Ready now or a few frames later.",
				"يملأ متغير مسار (نوع PathHolder) بالطريق من عنصر إلى آخر. جاهز الآن أو بعد إطارات قليلة.");
		st("navFindPathXY", "grid x1 y1 x2 y2 path", "\"\"|0|0|400|300|way", N + "findPathXY(%1$s, " + f(2) + ", " + f(3) + ", " + f(4) + ", " + f(5) + ", %6$s);",
				"Find path between points", "أوجد مساراً بين نقطتين", "Fills a path variable with the way between two points.", "يملأ متغير مسار بالطريق بين نقطتين.");
		st("navFollow", "body(Body) path speed mode(pathMode)", "current|way|150|ONCE", N + "follow(%1$s, %2$s, " + f(3) + ", " + q(4) + ");",
				"Follow path", "اتبع المسار",
				"Walks along a path (found or drawn), from its nearest point ahead. ONCE, LOOP (patrol) or PING_PONG. Physical elements move by velocity.",
				"يمشي على مسار (موجود أو مرسوم) من أقرب نقطة أمامه. ONCE أو LOOP (دورية) أو PING_PONG. العناصر الفيزيائية تتحرك بالسرعة.");
		st("navChase", "body(Body) target(Body) speed grid", "current|current|150|\"\"", N + "chase(%1$s, %4$s, %2$s, " + f(3) + ");",
				"Chase on the grid", "طارد على الشبكة", "Runs after a target around the walls; finds a new way when it moves or a door closes.",
				"يجري خلف هدف حول الجدران ويجد طريقاً جديداً عندما يتحرك أو يُغلق باب.");
		st("navFlee", "body(Body) target(Body) speed grid", "current|current|150|\"\"", N + "flee(%1$s, %4$s, %2$s, " + f(3) + ");",
				"Flee on the grid", "اهرب على الشبكة", "Runs away from a target to the farthest place it can reach.", "يهرب من هدف إلى أبعد مكان يمكنه الوصول إليه.");
		st("navPause", "body(Body)", "current", N + "pause(%1$s);", "Pause walking", "أوقف المشي مؤقتاً", "Stops on the path (resume goes on).", "يتوقف على المسار (الاستئناف يكمل).");
		st("navResume", "body(Body)", "current", N + "resume(%1$s);", "Resume walking", "استأنف المشي", "Goes on walking its path.", "يكمل المشي على مساره.");
		st("navStop", "body(Body)", "current", N + "stop(%1$s);", "Stop walking", "أوقف المشي", "Stops following / chasing for good.", "يتوقف عن التتبع أو المطاردة نهائياً.");
		st("navSetSpeed", "body(Body) speed", "current|200", N + "setSpeed(%1$s, " + f(2) + ");", "Set walking speed", "اضبط سرعة المشي",
				"Speed of a walking element (px/s in 2D, m/s in 3D).", "سرعة العنصر الماشي (بكسل/ث في 2D، م/ث في 3D).");
		st("navAddObstacle", "grid obstacle(Body)", "\"\"|current", N + "addObstacle(%1$s, %2$s);", "Add obstacle", "أضف عائقاً",
				"The element blocks the cells it covers (followed when it moves, opened when it is destroyed).", "يسد العنصر الخلايا التي يغطيها (يُتابَع عندما يتحرك، وتنفتح عند حذفه).");
		st("navRemoveObstacle", "grid obstacle(Body)", "\"\"|current", N + "removeObstacle(%1$s, %2$s);", "Remove obstacle", "أزل العائق",
				"Its cells open again (a door that opens).", "تنفتح خلاياه من جديد (باب يُفتح).");
		st("navCloseCell", "grid x y", "\"\"|0|0", N + "setCell(%1$s, " + f(2) + ", " + f(3) + ", true);", "Close cell at", "أغلق الخلية عند",
				"The cell under the point becomes a wall.", "تصبح الخلية تحت النقطة جداراً.");
		st("navOpenCell", "grid x y", "\"\"|0|0", N + "setCell(%1$s, " + f(2) + ", " + f(3) + ", false);", "Open cell at", "افتح الخلية عند",
				"The cell under the point can be walked again.", "يمكن المشي على الخلية تحت النقطة من جديد.");
		st("navCellCost", "grid x y cost", "\"\"|0|0|3", N + "setCellCost(%1$s, " + f(2) + ", " + f(3) + ", " + f(4) + ");", "Set cell slowness", "اضبط بطء الخلية",
				"1 = normal ... 9 = very slow (mud, water): paths avoid slow cells.", "1 = عادي ... 9 = بطيء جداً (طين، ماء): المسارات تتجنب الخلايا البطيئة.");
		st("navPlace", "body(Body) x y", "current|400|300", N + "place(%1$s, " + f(2) + ", " + f(3) + ");", "Put element at", "ضع العنصر عند",
				"Puts the center of the element at a point (px in 2D, meters x, z in 3D) and stops it.", "يضع مركز العنصر عند نقطة (بكسل في 2D، أمتار x و z في 3D) ويوقفه.");
		st("navPathAdd", "path x y", "way|0|0", N + "addPoint(%1$s, " + f(2) + ", " + f(3) + ");", "Add point to path", "أضف نقطة للمسار",
				"Adds a point at the end of a path variable.", "يضيف نقطة في نهاية متغير المسار.");
		st("navPathClear", "path", "way", N + "clear(%1$s);", "Clear path", "أفرغ المسار", "Removes every point of a path.", "يزيل كل نقاط المسار.");
		st("navPathReverse", "path", "way", N + "reverse(%1$s);", "Reverse path", "اعكس المسار", "The last point becomes the first.", "تصبح النقطة الأخيرة هي الأولى.");
		cb("ifWalkable", "x y", "0|0", N + "walkable(\"\", " + f(1) + ", " + f(2) + ")", "If walkable at", "إذا كان المشي ممكناً عند",
				"Runs the first part when an agent can stand at the point (scene's grid).", "ينفذ الجزء الأول إذا أمكن الوقوف عند النقطة (شبكة المشهد).");
		rp("walkable at ___ ___", N + "walkable(\"\", (float)(%1$s), (float)(%2$s))", 'b', "nn", "يمكن المشي عند ___ ___",
				"True when an agent can stand at the point (scene's grid).", "صحيح إذا أمكن الوقوف عند النقطة (شبكة المشهد).");
		rp("___ is walking", N + "isFollowing(%1$s)", 'b', "e", "___ يمشي", "True while the element walks a path or chases.", "صحيح أثناء مشي العنصر على مسار أو مطاردته.");
		rp("center x of ___", N + "xOf(%1$s)", 'n', "e", "x مركز ___", "x of the element's center (px in 2D, meters in 3D).", "x لمركز العنصر (بكسل في 2D، أمتار في 3D).");
		rp("center y of ___", N + "yOf(%1$s)", 'n', "e", "y مركز ___", "y of the element's center in 2D (px); its z on the ground in 3D.", "y لمركز العنصر في 2D (بكسل)؛ و z على الأرض في 3D.");
		rp("distance between ___ and ___", N + "distance(%1$s, %2$s)", 'n', "ee", "المسافة بين ___ و ___", "Distance between the centers of two elements.", "المسافة بين مركزي عنصرين.");
		rp("path ___ was found", N + "found(%1$s)", 'b', "p", "تم إيجاد المسار ___", "True when the search of the path is done and found a way.", "صحيح عندما ينتهي البحث ويجد طريقاً.");
		rp("no way in path ___", N + "notFound(%1$s)", 'b', "p", "لا طريق في المسار ___", "True when the search found no way.", "صحيح عندما لا يجد البحث طريقاً.");
		rp("length of path ___", N + "length(%1$s)", 'n', "p", "طول المسار ___", "Total length of the path.", "الطول الكلي للمسار.");
		rp("points in path ___", N + "size(%1$s)", 'n', "p", "عدد نقاط المسار ___", "How many points the path has.", "كم نقطة في المسار.");
		rp("x of point ___ of path ___", N + "pointX(%2$s, (float)(%1$s))", 'n', "np", "x للنقطة ___ من المسار ___", "x of a point (from 0).", "x لنقطة (من 0).");
		rp("y of point ___ of path ___", N + "pointY(%2$s, (float)(%1$s))", 'n', "np", "y للنقطة ___ من المسار ___", "y of a point (z in 3D).", "y لنقطة (z في 3D).");
		rp("nearest point of path ___ to ___", N + "nearest(%1$s, %2$s)", 'n', "pe", "أقرب نقطة من المسار ___ إلى ___", "Index of the point closest to an element.", "رقم النقطة الأقرب إلى عنصر.");
		rp("distance left for ___", N + "remaining(%1$s)", 'n', "e", "المسافة المتبقية لـ ___", "Length of the path still to walk.", "طول المسار المتبقي للمشي.");

		// ---------------------------------------------------------------- Timeline & Tween
		cat(TIMELINE, 0xFF8E24AA, BOTH, "Timeline & Tween", "الخط الزمني والتحريك");
		st("tlPlay", "name(timeline)", "intro", A + "play(activeStage(), " + q(1) + ");", "Play timeline", "شغّل الخط الزمني",
				"Plays a timeline made in the Timeline panel on the elements of its tracks.", "يشغّل خطاً زمنياً صنعته في لوحة الخط الزمني على عناصر مساراته.");
		st("tlPlayOn", "name(timeline) body(Body)", "jump|current", A + "play(activeStage(), " + q(1) + ", %2$s);", "Play timeline on element", "شغّل الخط الزمني على عنصر",
				"Plays a timeline on another element (its tracks marked @self move this element): one animation for many enemies.",
				"يشغّل خطاً زمنياً على عنصر آخر (مسارات @self تحرك هذا العنصر): حركة واحدة لأعداء كثيرين.");
		st("tlStop", "name(timeline)", "intro", A + "stop(activeStage(), " + q(1) + ");", "Stop timeline", "أوقف الخط الزمني", "The elements stay where they are.", "تبقى العناصر في أماكنها.");
		st("tlPause", "name(timeline)", "intro", A + "pause(activeStage(), " + q(1) + ");", "Pause timeline", "أوقف الخط الزمني مؤقتاً", "Freezes it (resume goes on).", "يجمده (الاستئناف يكمل).");
		st("tlResume", "name(timeline)", "intro", A + "resume(activeStage(), " + q(1) + ");", "Resume timeline", "استأنف الخط الزمني", "Goes on playing.", "يكمل التشغيل.");
		st("tlSeek", "name(timeline) seconds", "intro|0", A + "seek(activeStage(), " + q(1) + ", " + f(2) + ");", "Jump to time", "اقفز إلى وقت",
				"Moves the playing timeline to a time (seconds).", "ينقل الخط الزمني العامل إلى وقت (بالثواني).");
		st("tlSpeed", "name(timeline) speed", "intro|1", A + "setSpeed(activeStage(), " + q(1) + ", " + f(2) + ");", "Timeline speed", "سرعة الخط الزمني",
				"1 = normal, 2 = twice as fast, 0.5 = slow motion.", "1 = عادي، 2 = ضعف السرعة، 0.5 = حركة بطيئة.");
		st("tlReverse", "name(timeline)", "intro", A + "reverse(activeStage(), " + q(1) + ");", "Reverse timeline", "اعكس الخط الزمني",
				"Plays backward from where it is (again: forward).", "يعمل للخلف من مكانه (مرة أخرى: للأمام).");
		st("tween", "body(Body) prop(animProp) value seconds ease(ease)", "current|x|400|1|smooth",
				A + "tween(%1$s, " + q(2) + ", %3$s, " + f(4) + ", " + q(5) + ");", "Tween", "حرّك بنعومة",
				"Changes a property smoothly to a value in seconds: x, y, rotation, Scale X, Opacity, Tint \"#FF0000\", Text, var:score...",
				"يغيّر خاصية بنعومة إلى قيمة خلال ثوانٍ: x و y و rotation و Scale X و Opacity و Tint \"#FF0000\" و Text و var:score...");
		st("tweenFull", "body(Body) prop(animProp) value seconds ease(ease) startDelay repeat yoyo(Boolean)", "current|Scale X|1.3|0.4|sine|0|-1|true",
				A + "tween(%1$s, " + q(2) + ", %3$s, " + f(4) + ", " + q(5) + ", " + f(6) + ", " + i(7) + ", %8$s);", "Tween with delay and repeat", "حرّك بتأخير وتكرار",
				"Starts after delay seconds and plays repeat more times (-1 = forever); back and forth goes to the value and back (pulse, float).",
				"يبدأ بعد التأخير ويتكرر بعدد التكرار (-1 = للأبد)؛ ذهاب وإياب يذهب إلى القيمة ويعود (نبض، طفو).");
		st("tweenStop", "body(Body)", "current", A + "stopTweens(%1$s);", "Stop tweens", "أوقف الحركات", "Stops every tween of the element.", "يوقف كل حركات العنصر.");
		rp("timeline ___ is playing", A + "isPlaying(activeStage(), String.valueOf(%1$s))", 'b', "t", "الخط الزمني ___ يعمل", "True while the timeline plays.", "صحيح أثناء تشغيل الخط الزمني.");
		rp("time of timeline ___", A + "time(activeStage(), String.valueOf(%1$s))", 'n', "t", "وقت الخط الزمني ___", "Seconds since it started.", "الثواني منذ بدايته.");
		rp("duration of timeline ___", A + "duration(activeStage(), String.valueOf(%1$s))", 'n', "t", "مدة الخط الزمني ___", "Its length in seconds.", "طوله بالثواني.");
		rp("___ is tweening", A + "isTweening(%1$s)", 'b', "e", "___ يتحرك", "True while a tween of the element runs.", "صحيح أثناء حركة للعنصر.");

		// ---------------------------------------------------------------- Network (local multiplayer)
		cat(NETWORK, 0xFF43A047, BOTH, "Network (Wi-Fi play)", "الشبكة (لعب واي فاي)");
		st("netHost", "room", "\"\"", NET + "host(" + str(1) + ");", "Host a game", "استضف لعبة",
				"This phone opens a room on the Wi-Fi / hotspot and becomes player 1 (room \"\" = the NETWORK element's name).",
				"يفتح هذا الهاتف غرفة على الواي فاي أو نقطة الاتصال ويصبح اللاعب 1 (الغرفة \"\" = اسم عنصر الشبكة).");
		st("netSearch", "", "", NET + "findGames();", "Search for games", "ابحث عن ألعاب", "Looks for rooms on the network: \"When a game is found\" for each one.",
				"يبحث عن غرف على الشبكة: \"عند إيجاد لعبة\" لكل واحدة.");
		st("netJoin", "index", "0", NET + "join(" + i(1) + ");", "Join game number", "انضم إلى اللعبة رقم", "Joins a room found by the search (0 = the first).",
				"ينضم إلى غرفة وجدها البحث (0 = الأولى).");
		st("netJoinRoom", "room", "\"Room\"", NET + "joinRoom(" + str(1) + ");", "Join room", "انضم إلى الغرفة", "Joins a room by its name (or an address like 192.168.1.5).",
				"ينضم إلى غرفة باسمها (أو بعنوان مثل 192.168.1.5).");
		st("netLeave", "", "", NET + "leave();", "Leave the game", "غادر اللعبة", "Leaves the room (the host closes it for everybody).", "يغادر الغرفة (المضيف يغلقها للجميع).");
		st("netStart", "scene(scene)", "game", NET + "startForAll(" + q(1) + ");", "Start game for all", "ابدأ اللعبة للجميع",
				"Host: opens the scene on every phone (\"When the game starts\").", "المضيف: يفتح المشهد على كل الهواتف (\"عند بدء اللعبة\").");
		st("netLoadScene", "scene(scene)", "game", NET + "loadSceneForAll(" + q(1) + ");", "Load scene for all", "حمّل المشهد للجميع", "Host: every phone goes to this scene.",
				"المضيف: ينتقل كل هاتف إلى هذا المشهد.");
		st("netName", "name", "\"Player\"", NET + "setPlayerName(" + str(1) + ");", "Set my player name", "اضبط اسم لاعبي", "The name the other players see.", "الاسم الذي يراه اللاعبون الآخرون.");
		st("netSendAll", "message data", "\"hit\"|\"\"", NET + "sendToAll(" + str(1) + ", %2$s);", "Send to all", "أرسل للجميع",
				"A message to every other phone: \"When a message arrives\" (name, data, from).", "رسالة لكل الهواتف الأخرى: \"عند وصول رسالة\" (name، data، from).");
		st("netSendHost", "message data", "\"input\"|\"\"", NET + "sendToHost(" + str(1) + ", %2$s);", "Send to host", "أرسل للمضيف", "A message to the host only.", "رسالة للمضيف فقط.");
		st("netSendTo", "player message data", "2|\"hello\"|\"\"", NET + "sendTo(" + i(1) + ", " + str(2) + ", %3$s);", "Send to player", "أرسل للاعب",
				"A message to one player (by number).", "رسالة للاعب واحد (برقمه).");
		st("netRunAll", "message data", "\"boom\"|\"\"", NET + "runForAll(" + str(1) + ", %2$s);", "Run event at all", "نفّذ الحدث عند الجميع",
				"\"When a message arrives\" runs on every phone, this one too (effects everybody must see).", "\"عند وصول رسالة\" يعمل على كل الهواتف وهذا منها (تأثيرات يجب أن يراها الجميع).");
		st("netSpawn", "body(Body) var player", "current|copy|1", "com.star4droid.template.Utils.PlayerItem %2$s = " + NET + "spawn(%1$s, " + i(3) + ");",
				"Create networked copy for player", "أنشئ نسخة شبكية للاعب",
				"Host: copies an element on every phone, controlled by a player (1 = host). Use the variable name after it.",
				"المضيف: ينسخ عنصراً على كل الهواتف يتحكم به لاعب (1 = المضيف). استخدم اسم المتغير بعده.");
		st("netDespawn", "body(Body)", "current", NET + "despawn(%1$s);", "Delete networked element", "احذف العنصر الشبكي", "Removes it on every phone.", "يزيله من كل الهواتف.");
		st("netOwner", "body(Body) player", "current|1", NET + "setOwner(%1$s, " + i(2) + ");", "Give element to player", "أعطِ العنصر للاعب",
				"Host: another player controls it from now on.", "المضيف: يتحكم به لاعب آخر من الآن.");
		st("netShowLobby", "", "", NET + "showLobby();", "Show lobby", "اعرض صالة الانتظار", "The ready-made lobby: host, rooms, players, start.", "صالة الانتظار الجاهزة: استضافة، غرف، لاعبون، ابدأ.");
		st("netHideLobby", "", "", NET + "hideLobby();", "Hide lobby", "أخفِ صالة الانتظار", "Closes the lobby window.", "يغلق نافذة صالة الانتظار.");
		cb("ifHost", "", "", NET + "isHost()", "If I am the host", "إذا كنت المضيف", "The host runs the game rules (score, spawning, winner).", "المضيف ينفذ قواعد اللعبة (النقاط، الظهور، الفائز).");
		cb("ifMine", "body(Body)", "current", NET + "isMine(%1$s)", "If element is mine", "إذا كان العنصر لي",
				"True on the phone that controls the element: move it there (joystick), the others just show it.", "صحيح على الهاتف المتحكم بالعنصر: حركه هناك (عصا التحكم)، والبقية تعرضه فقط.");
		rp("I am the host", NET + "isHost()", 'b', "", "أنا المضيف", "True on the phone that opened the room.", "صحيح على الهاتف الذي فتح الغرفة.");
		rp("I am online", NET + "isConnected()", 'b', "", "أنا متصل", "True while hosting or joined.", "صحيح أثناء الاستضافة أو الانضمام.");
		rp("game started", NET + "gameStarted()", 'b', "", "بدأت اللعبة", "True once the host pressed start.", "صحيح بعد أن يضغط المضيف ابدأ.");
		rp("___ is mine", NET + "isMine(%1$s)", 'b', "e", "___ لي", "True on the phone that controls the element.", "صحيح على الهاتف المتحكم بالعنصر.");
		rp("my player number", NET + "myId()", 'n', "", "رقم لاعبي", "1 = host, 2, 3... for the others.", "1 = المضيف، 2، 3... للبقية.");
		rp("player count", NET + "playerCount()", 'n', "", "عدد اللاعبين", "Players in the game, me included.", "اللاعبون في اللعبة وأنا منهم.");
		rp("max players", NET + "maxPlayers()", 'n', "", "أقصى عدد للاعبين", "Seats of the room.", "مقاعد الغرفة.");
		rp("player number at ___", NET + "playerAt((int)(%1$s))", 'n', "n", "رقم اللاعب في الموضع ___", "Number of the n-th player (from 0).", "رقم اللاعب رقم n (من 0).");
		rp("name of player ___", NET + "playerName((int)(%1$s))", 't', "n", "اسم اللاعب ___", "Name of a player by number.", "اسم لاعب برقمه.");
		rp("my name", NET + "myName()", 't', "", "اسمي", "My player name.", "اسم لاعبي.");
		rp("ping", NET + "ping()", 'n', "", "زمن الاستجابة", "Milliseconds to the host and back.", "ميلي ثانية إلى المضيف والعودة.");
		rp("ping of player ___", NET + "pingOf((int)(%1$s))", 'n', "n", "زمن استجابة اللاعب ___", "Host: milliseconds to a player.", "المضيف: ميلي ثانية إلى لاعب.");
		rp("owner of ___", NET + "ownerOf(%1$s)", 'n', "e", "مالك ___", "Number of the player that controls the element.", "رقم اللاعب المتحكم بالعنصر.");
		rp("element of player ___", NET + "playerElement((int)(%1$s))", 'n', "n", "عنصر اللاعب ___", "The copy of the player template of a player.", "نسخة قالب اللاعب الخاصة بلاعب.");
		rp("my element", NET + "myElement()", 'n', "", "عنصري", "The copy of the player template I control.", "نسخة قالب اللاعب التي أتحكم بها.");
		rp("games found", NET + "roomCount()", 'n', "", "الألعاب الموجودة", "How many rooms the search found.", "كم غرفة وجد البحث.");
		rp("name of game ___", NET + "roomName((int)(%1$s))", 't', "n", "اسم اللعبة ___", "Name of a room found (from 0).", "اسم غرفة موجودة (من 0).");
		rp("players in game ___", NET + "roomPlayers((int)(%1$s))", 'n', "n", "اللاعبون في اللعبة ___", "Players already in a room found.", "اللاعبون الموجودون في غرفة.");
		rp("my address", NET + "myAddress()", 't', "", "عنواني", "This phone's address on the Wi-Fi (for joining by address).", "عنوان هذا الهاتف على الواي فاي (للانضمام بالعنوان).");
		rp("network error", NET + "lastError()", 't', "", "خطأ الشبكة", "Why the last join / host failed.", "سبب فشل آخر انضمام أو استضافة.");
		// ---- game tools: tags, searches, fixed step, groups (classes of com.star4droid.template.game / nav.Crowd)
		String G = "com.star4droid.template.game.", IT = "com.star4droid.template.Utils.PlayerItem";
		cat(GAME, 0xFF5E35B1, BOTH, "Game tools (tags, groups)", "أدوات اللعبة (وسوم ومجموعات)");
		fd("tag", "tag", "الوسم");
		fd("radius", "distance", "المسافة");
		fd("rate", "times per second", "مرات في الثانية");
		fd("each", "name it", "سمِّه");
		s.def(cat, col, "forEachTag", "tag each", "\"enemy\"|it", true,
				"{ final " + G + "ItemList _l%2$s = " + G + "Query.withTag(String.valueOf(%1$s));\nfor(int _i%2$s = 0; _i%2$s < _l%2$s.size(); _i%2$s++){\nfinal " + IT + " %2$s = _l%2$s.get(_i%2$s);\n%3$s\n} }\n%5$s",
				dims, "For each element with tag", "لكل عنصر بالوسم",
				"Runs the blocks inside once for every living element that carries the tag (the Tags behavior gives tags). Inside, use the name on the right (it) wherever an element is asked.",
				"ينفذ البلوكات التي بداخله مرة لكل عنصر حي يحمل الوسم (سلوك الوسوم يعطي الوسوم). في الداخل استخدم الاسم الذي على اليمين (it) حيثما يُطلب عنصر.");
		s.def(cat, col, "forEachNear", "body(Body) radius tag each", "current|200|\"enemy\"|it", true,
				"{ final " + G + "ItemList _l%4$s = " + G + "Query.around(%1$s, " + f(2) + ", String.valueOf(%3$s));\nfor(int _i%4$s = 0; _i%4$s < _l%4$s.size(); _i%4$s++){\nfinal " + IT + " %4$s = _l%4$s.get(_i%4$s);\n%5$s\n} }\n%7$s",
				dims, "For each tagged element near", "لكل عنصر موسوم قرب",
				"Runs the blocks inside for every element with the tag within the distance of an element (px in 2D, meters in 3D): damage in an area, units in range, pickups to attract.",
				"ينفذ البلوكات التي بداخله لكل عنصر يحمل الوسم ضمن المسافة من عنصر (بكسل في 2D، أمتار في 3D): ضرر في منطقة، وحدات في المدى، قطع تُجذب.");
		s.def(cat, col, "fixedStep", "rate", "20", true,
				G + "FixedStep.add(" + f(1) + ", new Runnable(){\n    public void run(){\n        %2$s\n    }\n});\n%4$s",
				dims, "Every fixed step", "عند كل خطوة ثابتة",
				"Put it in When the scene starts: the blocks inside then run this many times per second on every phone, fast or slow (game rules, economy, AI decisions).",
				"ضعه في حدث بدء المشهد: البلوكات التي بداخله تعمل بهذا العدد من المرات في الثانية على كل هاتف سريعاً كان أو بطيئاً (قواعد اللعبة، الاقتصاد، قرارات الذكاء).");
		st("groupWalkTag", "tag x y speed grid", "\"unit\"|400|300|150|\"\"", "com.star4droid.template.nav.Crowd.move(" + G + "Query.withTag(String.valueOf(%1$s)), %5$s, " + f(2) + ", " + f(3) + ", " + f(4) + ");",
				"Walk all with tag to point", "سيِّر كل أصحاب الوسم إلى نقطة",
				"Sends every element with the tag to a point of the Path grid as one group: one path search, they keep apart and settle around the point (grid \"\" = the scene's grid).",
				"يرسل كل عنصر يحمل الوسم إلى نقطة على شبكة المسارات كمجموعة واحدة: بحث واحد عن المسار، ويتباعدون ويستقرون حول النقطة (الشبكة \"\" = شبكة المشهد).");
		dims = SceneDims.D3;
		fd("template", "element to copy", "العنصر المنسوخ");
		fd("z", "z", "z");
		st("showEffect3D", "template(Body) x y z seconds", "current|0|1|0|1.5", G + "Pool3D.show(%1$s, " + f(2) + ", " + f(3) + ", " + f(4) + ", " + f(5) + ");",
				"Show effect copy at point", "أظهر نسخة مؤثر عند نقطة",
				"Shows a copy of a 3D element (an explosion, a spark, a marker) at a point for some seconds, then hides it and uses it again next time: no stutter with many effects. Keep the original hidden in the scene.",
				"يُظهر نسخة من عنصر ثلاثي الأبعاد (انفجار، شرارة، علامة) عند نقطة لعدد من الثواني ثم يخفيها ويعيد استخدامها في المرة القادمة: بلا تقطيع مع كثرة المؤثرات. اترك الأصل مخفياً في المشهد.");
		String BT = "com.star4droid.template.d3.Batch3D.";
		st("batchFollow3D", "template(Body) tag", "current|\"unit\"", "{ com.star4droid.template.d3.Batch3D _b = " + BT + "of(%1$s); if(_b != null) _b.follow(String.valueOf(%2$s)); }",
				"Draw all with tag as one batch", "ارسم كل أصحاب الوسم دفعة واحدة",
				"Draws every 3D element with the tag as a copy of this element's model, in very few draw calls: hundreds of the same unit, tree or bullet. The elements keep working as before (scripts, physics, touch). Animated models show the animation of the model element. Copies stand upright.",
				"يرسم كل عنصر ثلاثي الأبعاد يحمل الوسم كنسخة من مجسم هذا العنصر بأوامر رسم قليلة جداً: مئات من الوحدة نفسها أو الشجرة أو الطلقة. العناصر تبقى تعمل كما هي (السكربتات والفيزياء واللمس). المجسمات المتحركة تعرض حركة عنصر المجسم. النسخ تقف منتصبة.");
		st("batchTint3D", "template(Body) body(Body) color", "current|current|\"#FF4A3D\"", "{ com.star4droid.template.d3.Batch3D _b = " + BT + "of(%1$s); if(_b != null) _b.setTint(%2$s, String.valueOf(%3$s)); }",
				"Set batch tint of element", "اضبط لون العنصر في الدفعة",
				"Colors one element drawn by a batch (a team color): pick the batch's model element, the element and the color.",
				"يلوّن عنصراً واحداً ترسمه الدفعة (لون فريق): اختر عنصر مجسم الدفعة، ثم العنصر، ثم اللون.");
		String CV = "com.star4droid.template.d3.Canvas3D.";
		fd("canvas", "canvas name", "اسم اللوحة");
		fd("size", "size", "الحجم");
		fd("z1", "from z", "من z");
		st("canvasMake3D", "canvas size x1 z1 x2 z2 color", "\"fog\"|128|-50|-50|50|50|\"#000000DD\"", CV + "get(String.valueOf(%1$s), " + i(2) + ", " + i(2) + ").map(" + f(3) + ", " + f(4) + ", " + f(5) + ", " + f(6) + ").fill(String.valueOf(%7$s));",
				"Make paint canvas", "أنشئ لوحة رسم",
				"A picture the game paints while it runs: its size in pixels, the part of the ground it covers (two opposite corners, x and z) and the color it starts with. For fog of war start dark: #000000DD.",
				"صورة ترسمها اللعبة أثناء التشغيل: حجمها بالبكسل، وجزء الأرض الذي تغطيه (ركنان متقابلان، x و z)، ولون البداية. لضباب الحرب ابدأ بلون داكن: #000000DD.");
		st("canvasShow3D", "canvas body(Body)", "\"fog\"|current", CV + "get(String.valueOf(%1$s)).showOn(%2$s);",
				"Show canvas on element", "اعرض اللوحة على عنصر",
				"Shows the painted picture on a 3D element, see-through where the picture is: a flat plane a little above the map for fog of war.",
				"يعرض الصورة المرسومة على عنصر ثلاثي الأبعاد، شفافة حيث تكون الصورة شفافة: سطح مستوٍ فوق الخريطة قليلاً لضباب الحرب.");
		st("canvasFill3D", "canvas color", "\"fog\"|\"#000000DD\"", CV + "get(String.valueOf(%1$s)).fill(String.valueOf(%2$s));",
				"Fill canvas", "املأ اللوحة",
				"Paints the whole picture with one color (#00000000 = clear).", "يلوّن الصورة كلها بلون واحد (#00000000 = شفاف).");
		st("canvasCircle3D", "canvas x z radius color", "\"fog\"|0|0|12|\"#00000000\"", CV + "get(String.valueOf(%1$s)).softCircle(" + f(2) + ", " + f(3) + ", " + f(4) + ", String.valueOf(%5$s));",
				"Paint soft circle on canvas", "ارسم دائرة ناعمة على اللوحة",
				"Paints a circle with a soft edge around a ground point. With the clear color #00000000 it opens a hole in the fog around a unit.",
				"يرسم دائرة بحافة ناعمة حول نقطة على الأرض. باللون الشفاف #00000000 يفتح ثغرة في الضباب حول وحدة.");
		rp("canvas ___ cover at ___ ___", CV + "get(String.valueOf(%1$s)).alphaAt(" + "(float)(%2$s), (float)(%3$s))", 'n', "tnn", "تغطية اللوحة ___ عند ___ ___",
				"How much the picture covers a ground point (x, z): 0 = clear, 1 = fully covered. To hide enemies standing in the fog.", "مقدار تغطية الصورة لنقطة على الأرض (x و z): 0 = مكشوفة، 1 = مغطاة تماماً. لإخفاء الأعداء الواقفين في الضباب.");
		String D = "com.star4droid.template.d3.Draw3D.";
		fd("width", "width", "العرض");
		fd("color", "color", "اللون");
		fd("glow", "glowing", "متوهج");
		fd("x2", "to x", "إلى x");
		fd("y2", "to y", "إلى y");
		fd("z2", "to z", "إلى z");
		st("drawLine3D", "x y z x2 y2 z2 width color seconds glow", "0|1|0|5|1|0|0.2|\"#FFD54F\"|0.3|true", D + "line(" + f(1) + ", " + f(2) + ", " + f(3) + ", " + f(4) + ", " + f(5) + ", " + f(6) + ", " + f(7) + ", String.valueOf(%8$s), " + f(9) + ", (boolean)(%10$s));",
				"Draw line / beam", "ارسم خطاً أو شعاعاً",
				"A line between two points of the 3D world that always faces the camera, for some seconds (0 = this frame only). Glowing = a bright beam (laser, lightning, tracer).",
				"خط بين نقطتين في العالم ثلاثي الأبعاد يواجه الكاميرا دائماً، لعدد من الثواني (0 = هذا الإطار فقط). متوهج = شعاع ساطع (ليزر، برق، طلقة).");
		st("drawRing3D", "x y z radius width color seconds", "0|0|0|3|0.25|\"#6FFF9A\"|1", D + "ring(" + f(1) + ", " + f(2) + ", " + f(3) + ", " + f(4) + ", " + f(5) + ", String.valueOf(%6$s), " + f(7) + ");",
				"Draw ring on the ground", "ارسم حلقة على الأرض",
				"A flat ring on the ground around a point for some seconds: a range circle, an order marker, a shock wave.",
				"حلقة مسطحة على الأرض حول نقطة لعدد من الثواني: دائرة مدى، علامة أمر، موجة صدمة.");
		st("drawDisc3D", "x y z radius color seconds", "0|0|0|3|\"#000000AA\"|5", D + "disc(" + f(1) + ", " + f(2) + ", " + f(3) + ", " + f(4) + ", String.valueOf(%5$s), " + f(6) + ");",
				"Draw soft mark on the ground", "ارسم علامة ناعمة على الأرض",
				"A round mark that is strong in the middle and fades to its edge, for some seconds: a scorch mark, a glow, a puddle.",
				"علامة دائرية قوية في الوسط وتتلاشى نحو الحافة، لعدد من الثواني: أثر انفجار، وهج، بقعة.");
		st("ringOn3D", "body(Body) radius width color", "current|1.2|0.15|\"#6FFF9A\"", D + "ringOn(%1$s, " + f(2) + ", " + f(3) + ", String.valueOf(%4$s));",
				"Show ring under element", "أظهر حلقة تحت عنصر",
				"A ring on the ground that follows the element until \"Remove marks of element\": a selected unit.",
				"حلقة على الأرض تتبع العنصر حتى بلوك \"أزل علامات العنصر\": وحدة محددة.");
		st("shadowOn3D", "body(Body) radius color", "current|1|\"#00000088\"", D + "discOn(%1$s, " + f(2) + ", String.valueOf(%3$s));",
				"Show round shadow under element", "أظهر ظلاً دائرياً تحت عنصر",
				"A soft dark disc that follows the element: a very cheap shadow for many units (turn real shadows off for them).",
				"قرص داكن ناعم يتبع العنصر: ظل رخيص جداً لوحدات كثيرة (أطفئ الظلال الحقيقية لها).");
		st("trailOn3D", "body(Body) width color seconds glow", "current|0.3|\"#FFFFFFAA\"|0.6|false", D + "trailOn(%1$s, " + f(2) + ", String.valueOf(%3$s), " + f(4) + ", (boolean)(%5$s));",
				"Show trail behind element", "أظهر ذيلاً خلف عنصر",
				"A ribbon left behind the moving element that fades after some seconds: rockets, swords, fast cars.",
				"شريط يتركه العنصر المتحرك خلفه ويتلاشى بعد ثوانٍ: صواريخ، سيوف، سيارات سريعة.");
		st("clearMarks3D", "body(Body)", "current", D + "clearOn(%1$s);",
				"Remove marks of element", "أزل علامات العنصر",
				"Removes the rings, shadows and trails that follow the element.",
				"يزيل الحلقات والظلال والذيول التي تتبع العنصر.");
		dims = BOTH;
		String UL = "com.star4droid.template.ui.UIList.", UH = "(com.star4droid.template.Items.UIHolder)(Object)";
		fd("holder", "UI holder", "حامل الواجهة");
		fd("rowId", "row widget id", "معرّف عنصر الصف");
		fd("table", "table", "الجدول");
		fd("count", "count", "العدد");
		st("uiListFill", "holder(Body) rowId count", "current|\"row\"|5", UL + "fill(" + UH + "%1$s, String.valueOf(%2$s), " + i(3) + ");",
				"Repeat UI row", "كرّر صف الواجهة",
				"Shows this many copies of a widget designed once in the UI Maker (with everything inside it): a list, a shop grid, a level picker. The widgets of copy n get the designed id + _n (title_0, title_1...). Put the row in a Linear layout, a Grid or a Scroll view.",
				"يعرض هذا العدد من نسخ عنصر صُمِّم مرة واحدة في صانع الواجهات (بكل ما بداخله): قائمة، شبكة متجر، اختيار مراحل. عناصر النسخة n تأخذ المعرّف المصمَّم + _n (مثل title_0 و title_1). ضع الصف في تخطيط خطي أو شبكة أو عرض قابل للتمرير.");
		st("uiListTable", "holder(Body) rowId table", "current|\"row\"|\"units\"", UL + "fillFromTable(" + UH + "%1$s, String.valueOf(%2$s), String.valueOf(%3$s));",
				"Fill UI list from table", "املأ قائمة الواجهة من جدول",
				"One copy of the row for every row of a data table (data/NAME.csv). Inside each copy, a widget whose id equals a column name shows that cell: a label its text, an image its picture.",
				"نسخة من الصف لكل صف في جدول بيانات (data/NAME.csv). داخل كل نسخة، العنصر الذي معرّفه يساوي اسم عمود يعرض تلك الخانة: النص للملصق، والصورة لعنصر الصورة.");
		rp("UI id ___ of row ___", UL + "idOf(String.valueOf(%1$s), (int)(%2$s))", 't', "tn", "معرّف الواجهة ___ للصف ___",
				"The id of a widget inside a repeated row (name + _ + row number, from 0), for the UI blocks.", "معرّف عنصر داخل صف مكرر (الاسم + _ + رقم الصف، من 0) لبلوكات الواجهة.");
		String SH = "com.star4droid.template.d3.UserShader.";
		fd("gname", "value name", "اسم القيمة");
		st("shaderGlobal", "gname value", "\"wind\"|1", SH + "setGlobal(String.valueOf(%1$s), " + f(2) + ");",
				"Set shared shader value", "اضبط قيمة مشتركة للمظللات",
				"A number every shader of the project can read: declare uniform float u_NAME; in the shader code and set it here once (wind, danger, time of day).",
				"رقم يستطيع كل مظلل في المشروع قراءته: عرّف uniform float u_NAME; في كود المظلل واضبطه هنا مرة واحدة (رياح، خطر، وقت اليوم).");
		dims = SceneDims.D3;
		st("canvasToShaders3D", "canvas", "\"fog\"", "com.star4droid.template.d3.Canvas3D.get(String.valueOf(%1$s)).showToShaders();",
				"Show canvas to shaders", "اعرض اللوحة للمظللات",
				"Lets shaders read the painted picture by place in the world. Give the built-in shader fogofwar to the ground and the units: they darken where the canvas covers them, with no sheet over the map.",
				"يجعل المظللات تقرأ الصورة المرسومة حسب المكان في العالم. أعطِ المظلل الجاهز fogofwar للأرض والوحدات: تُعتَّم حيث تغطيها اللوحة، بلا سطح فوق الخريطة.");
		fd("contrast", "contrast", "التباين");
		fd("saturation", "saturation", "التشبع");
		fd("warmth", "warmth", "الدفء");
		fd("filmic", "soft highlights", "نعومة الإضاءة العالية");
		fd("paint", "paint", "الطلاء");
		fd("roughness", "roughness", "الخشونة");
		fd("transmission", "transmission", "الشفافية");
		fd("ior", "ior", "معامل الانكسار");
		fd("exposure", "exposure", "التعريض");
		fd("focus", "focus distance", "مسافة التركيز");
		fd("density", "density", "الكثافة");
		st("mirror3D", "body(Body)", "current", "com.star4droid.template.d3.B3.setMirror(%1$s);",
				"Make element the scene mirror", "اجعل العنصر مرآة المشهد",
				"A real reflection of the scene on one level surface: a polished floor, a wet street, a calm lake. An element with no shader gets the built-in mirror shader (choosing that shader in Properties does the same without this block). Shader Params: reflect 0..1, blur 0..1, streak 0..1 (long lights like wet asphalt), ripple 0..1 (moving water, rain), wet 0..1 (darker ground). One mirror per scene; it costs about half a frame more.",
				"انعكاس حقيقي للمشهد على سطح مستوٍ واحد: أرضية مصقولة أو شارع مبلل أو بحيرة هادئة. العنصر الذي ليس له مظلل يأخذ مظلل المرآة الجاهز (واختيار هذا المظلل من الخصائص يفعل نفس الشيء بدون هذا البلوك). قيم المظلل: قوة الانعكاس والضبابية وتمدد الأضواء مثل الإسفلت المبلل وتموج الماء والمطر وغمق الأرض المبللة، كلها من 0 إلى 1. مرآة واحدة لكل مشهد، وتكلف نحو نصف إطار إضافي.");
		st("bloom3D", "strength threshold radius", "1|0.7|1", "com.star4droid.template.d3.B3.setBloom(" + f(1) + ", " + f(2) + ", " + f(3) + ");",
				"Set glow (bloom)", "اضبط التوهج",
				"Glow around bright things: neon signs, lamps, lit windows, the sun on metal. Strength 0 = off, 1 = normal, up to 3; threshold 0..1 = how bright a pixel must be to glow (lower = more glows); radius 0.5..3 = how far it spreads. Works with any screen effect; off on LOW graphics quality.",
				"توهج حول الأشياء المضيئة: لافتات النيون والمصابيح والنوافذ المضاءة ولمعان الشمس على المعدن. القوة 0 = إيقاف و1 = عادي حتى 3، والحد من 0 إلى 1 = مدى سطوع البكسل ليتوهج (الأقل = توهج أكثر)، والنصف قطر من 0.5 إلى 3 = مدى انتشاره. يعمل مع أي تأثير شاشة، ويتوقف في جودة الرسوميات المنخفضة.");
		st("paintVariant3D", "body(Body) paint", "current|\"Carmine Candy\"", "com.star4droid.template.d3.B3.setPaintVariant(%1$s, " + str(2) + ");",
				"Set paint variant", "اختر طلاء الموديل",
				"Changes the paint of a model that comes with several (glTF material variants, like the colors of a car): its name, a number from 1, or empty text for the original paint. The names are listed in the element's Paint Variant property.",
				"يغير طلاء موديل يأتي بعدة طلاءات (مثل ألوان سيارة): اسم الطلاء أو رقمه من 1، أو نص فارغ للطلاء الأصلي. الأسماء موجودة في خاصية الطلاء في خصائص العنصر.");
		st("clearcoat3D", "body(Body) amount roughness", "current|1|0.03", "com.star4droid.template.d3.B3.setClearcoat(%1$s, " + f(2) + ", " + f(3) + ");",
				"Set clear coat", "اضبط الطلاء اللامع",
				"A shiny clear layer over the surface, like car paint or varnished wood: amount 0..1 (0 = off), roughness of the layer 0..1 (0 = mirror-like). Realistic render mode (PBR).",
				"طبقة شفافة لامعة فوق السطح مثل طلاء السيارات أو الخشب الملمع: الكمية من 0 إلى 1 (0 = إيقاف)، وخشونة الطبقة من 0 إلى 1 (0 = مثل المرآة). في وضع الرسم الواقعي.");
		st("glass3D", "body(Body) transmission ior", "current|1|1.5", "com.star4droid.template.d3.B3.setGlass(%1$s, " + f(2) + ", " + f(3) + ");",
				"Make element glass", "اجعل العنصر زجاجا",
				"See-through glass that bends what is behind it: transmission 0..1 (1 = clear glass, 0 = solid), ior 1..2.5 (1.5 glass, 1.33 water). Lower roughness = clearer, higher = frosted. Realistic render mode (PBR).",
				"زجاج شفاف يحني ما خلفه: الشفافية من 0 إلى 1 (1 = زجاج صافٍ، 0 = صلب)، ومعامل الانكسار من 1 إلى 2.5 (1.5 زجاج، 1.33 ماء). الخشونة الأقل = أصفى والأعلى = زجاج مصنفر. في وضع الرسم الواقعي.");
		st("screenReflection3D", "body(Body) amount", "current|0.6", "com.star4droid.template.d3.B3.setScreenReflection(%1$s, " + f(2) + ");",
				"Set screen reflection", "اضبط انعكاس الشاشة",
				"Shows what is on the screen reflected on this element (wet floors, polished cars, still water at any angle): 0..1. Only things visible on the screen can be reflected. Realistic render mode, while playing.",
				"يعرض ما على الشاشة منعكسا على هذا العنصر (أرضيات مبللة، سيارات لامعة، ماء ساكن بأي زاوية): من 0 إلى 1. لا ينعكس إلا ما يظهر على الشاشة. في وضع الرسم الواقعي أثناء اللعب.");
		st("refreshProbes3D", "", "", "com.star4droid.template.d3.B3.refreshProbes();",
				"Refresh reflection probes", "حدّث مجسات الانعكاس",
				"The reflection probes (PROBE shape) take their 360 pictures again: call it after turning lights on or off or moving big elements inside a room.",
				"تلتقط مجسات الانعكاس (شكل PROBE) صورها الكاملة من جديد: استدعه بعد تشغيل الأضواء أو إطفائها أو تحريك عناصر كبيرة داخل غرفة.");
		st("hdr3D", "on(Boolean) exposure", "true|1", "com.star4droid.template.d3.B3.setHdr(%1$s, " + f(2) + ");",
				"Set HDR light", "اضبط الإضاءة العالية المدى",
				"Wide light range with a film-like curve: bright skies, the sun and lamps keep their detail instead of turning flat white. Exposure 1 = normal, higher = brighter.",
				"مدى إضاءة واسع بمنحنى سينمائي: تحتفظ السماء الساطعة والشمس والمصابيح بتفاصيلها بدل أن تصبح بيضاء مسطحة. التعريض 1 = عادي والأعلى = أسطع.");
		st("dof3D", "amount focus", "0.5|0", "com.star4droid.template.d3.B3.setDepthOfField(" + f(1) + ", " + f(2) + ");",
				"Set depth of field", "اضبط عمق الميدان",
				"Blurs what is far from the focus, like a real camera: amount 0..1 (0 = off), focus distance in meters (0 = the thing in the middle of the screen).",
				"يطمس ما هو بعيد عن نقطة التركيز مثل الكاميرا الحقيقية: الكمية من 0 إلى 1 (0 = إيقاف)، ومسافة التركيز بالمتر (0 = الشيء في وسط الشاشة).");
		st("motionBlur3D", "amount", "0.5", "com.star4droid.template.d3.B3.setMotionBlur(" + f(1) + ");",
				"Set motion blur", "اضبط ضبابية الحركة",
				"Blur when the camera turns or moves fast (racing, action): 0 = off, 1 = strong.",
				"ضبابية عندما تدور الكاميرا أو تتحرك بسرعة (سباق، أكشن): 0 = إيقاف و1 = قوية.");
		st("lensFlare3D", "amount", "0.6", "com.star4droid.template.d3.B3.setLensFlare(" + f(1) + ");",
				"Set lens flare", "اضبط وهج العدسة",
				"Circles of light and a glare across the picture when the sun is in view: 0 = off, 1 = strong.",
				"دوائر ضوء ووهج عبر الصورة عندما تكون الشمس ظاهرة: 0 = إيقاف و1 = قوي.");
		st("lightShafts3D", "amount", "0.6", "com.star4droid.template.d3.B3.setLightShafts(" + f(1) + ");",
				"Set light shafts", "اضبط أشعة الشمس",
				"Rays of sunlight through gaps (trees, windows, clouds) when the sun is in view: 0 = off, 1 = strong.",
				"أشعة الشمس عبر الفتحات (الأشجار، النوافذ، الغيوم) عندما تكون الشمس ظاهرة: 0 = إيقاف و1 = قوية.");
		st("heightFog3D", "density height", "0.4|3", "com.star4droid.template.d3.B3.setHeightFog(" + f(1) + ", " + f(2) + ");",
				"Set height fog", "اضبط الضباب المنخفض",
				"Fog that lies low and thins out going up (valleys, morning mist, swamps): density 0..1 (0 = off), height in meters.",
				"ضباب يبقى منخفضا ويخف كلما ارتفعنا (الوديان، ضباب الصباح، المستنقعات): الكثافة من 0 إلى 1 (0 = إيقاف)، والارتفاع بالمتر.");
		st("mirrorOff3D", "", "", "com.star4droid.template.d3.B3.setMirror(null);",
				"Turn scene mirror off", "أوقف مرآة المشهد",
				"Stops drawing the reflection (a low graphics setting, or a level without a mirror).",
				"يوقف رسم الانعكاس (إعداد رسوميات منخفض أو مرحلة بلا مرآة).");
		st("look3D", "contrast saturation warmth filmic", "1.1|1.15|0.1|0.5", "com.star4droid.template.d3.B3.setLook(" + f(1) + ", " + f(2) + ", " + f(3) + ", " + f(4) + ");",
				"Set picture look", "اضبط مظهر الصورة",
				"Colors of the whole 3D picture, with or without a screen effect: contrast and saturation (1 = unchanged), warmth from -1 cold to 1 warm, soft highlights 0..1 (a film-like curve).",
				"ألوان الصورة ثلاثية الأبعاد كلها، مع تأثير شاشة أو بدونه: التباين والتشبع (1 = بلا تغيير)، الدفء من -1 بارد إلى 1 دافئ، ونعومة الإضاءة العالية من 0 إلى 1 (منحنى سينمائي).");
		dims = BOTH;
		String NA = "com.star4droid.template.nav.NavAreas.";
		fd("area", "area number", "رقم المنطقة");
		fd("height", "height", "الارتفاع");
		fd("terrain", "terrain", "التضاريس");
		st("navAreaRect", "x1 y1 x2 y2 area grid", "0|0|200|200|1|\"\"", NA + "setRect(%6$s, " + f(1) + ", " + f(2) + ", " + f(3) + ", " + f(4) + ", " + i(5) + ");",
				"Set ground area of cells", "اضبط نوع أرض الخانات",
				"Gives a kind of ground (area 0..15: 0 ordinary, and for example 1 water, 2 road) to the cells of the Path grid inside a rectangle. Group walkers limited to some areas only use those (boats on water, cars on roads).",
				"يعطي نوع أرض (منطقة 0..15: 0 عادية، ومثلاً 1 ماء، 2 طريق) لخانات شبكة المسارات داخل مستطيل. المشاة ضمن مجموعة المحدودون بمناطق معينة يستخدمونها فقط (قوارب على الماء، سيارات على الطرق).");
		dims = SceneDims.D3;
		st("navAreaBelow", "terrain(Body) height area grid", "current|0|1|\"\"", NA + "markBelowHeight(%4$s, %1$s, " + f(2) + ", " + i(3) + ");",
				"Set area of cells below height", "اضبط منطقة الخانات تحت ارتفاع",
				"Gives an area to every cell of the Path grid whose terrain is lower than a height: the water of a whole map in one block.",
				"يعطي منطقة لكل خانة في شبكة المسارات تضاريسها أدنى من ارتفاع معين: ماء الخريطة كلها ببلوك واحد.");
		dims = BOTH;
		rp("count with tag ___", G + "Query.count(String.valueOf(%1$s))", 'n', "t", "عدد أصحاب الوسم ___", "How many living elements carry the tag.", "كم عنصراً حياً يحمل الوسم.");
		rp("nearest element to ___ with tag ___", G + "Query.nearest(%1$s, String.valueOf(%2$s))", 'n', "et", "الأقرب إلى ___ بالوسم ___", "The closest living element with the tag (nothing when there is none).", "أقرب عنصر حي يحمل الوسم (لا شيء إن لم يوجد).");
		rp("table ___ row ___ text of ___", G + "Tables.text(String.valueOf(%1$s), String.valueOf(%2$s), String.valueOf(%3$s))", 't', "ttt", "الجدول ___ الصف ___ نص ___",
				"A cell of the data table data/NAME.csv as text: table name, row name (first column), column name.", "خانة من جدول البيانات data/NAME.csv كنص: اسم الجدول، اسم الصف (العمود الأول)، اسم العمود.");
		rp("table ___ row ___ number of ___", G + "Tables.number(String.valueOf(%1$s), String.valueOf(%2$s), String.valueOf(%3$s))", 'n', "ttt", "الجدول ___ الصف ___ رقم ___",
				"A cell of a data table as a number (0 when empty). Rows with an inherits column take empty cells from the row named there.", "خانة من جدول بيانات كرقم (0 إن كانت فارغة). الصف الذي له عمود inherits يأخذ خاناته الفارغة من الصف المسمى فيه.");
		rp("rows in table ___", G + "Tables.rowCount(String.valueOf(%1$s))", 'n', "t", "عدد صفوف الجدول ___", "How many rows the data table has.", "كم صفاً في جدول البيانات.");
		rp("name of row ___ in table ___", G + "Tables.rowAt(String.valueOf(%2$s), (int)(%1$s))", 't', "nt", "اسم الصف ___ في الجدول ___", "Name of the n-th row (from 0): to walk a table with a repeat block.", "اسم الصف رقم n (من 0): للمرور على جدول ببلوك تكرار.");
		rp("___ has tag ___", G + "Tags.has(%1$s, String.valueOf(%2$s))", 'b', "et", "___ له الوسم ___", "True when the element carries the tag.", "صحيح عندما يحمل العنصر الوسم.");
		s = null;
	}
}
