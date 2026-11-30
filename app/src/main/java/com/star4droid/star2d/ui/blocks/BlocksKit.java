package com.star4droid.star2d.ui.blocks;

import com.star4droid.star2d.blocks.SceneDims;

/**
 * Blocks of the general kit ({@code com.star4droid.template.kit.Kit}): tags and searches by place, lists and maps, signals
 * and states, the fixed step with repeatable random numbers, commands that run in the same step on every phone, and
 * touch gestures. Fully qualified, Java 7 only (the event code compiles on the phone). 2D and 3D scenes; units are px
 * in 2D and meters on the ground (x, z) in 3D, like the Navigation blocks. Same {@link Blocks3D.Sink} as the other sets.
 */
public final class BlocksKit {
	private BlocksKit() {
	}

	static final String K = "com.star4droid.template.kit.Kit.", LIST = "com.star4droid.template.kit.KList", MAP = "com.star4droid.template.kit.KMap",
			ITEM = "com.star4droid.template.Utils.PlayerItem";

	public static final String TAGS = "Tags & Search", LISTS = "Lists & Maps", SIGNALS = "Signals & States", STEPS = "Steps & Commands";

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

	private static String str(int i) {
		return "String.valueOf(%" + i + "$s)";
	}

	private static void st(String title, String fields, String defaults, String code, String en, String ar, String ie, String ia) {
		s.def(cat, col, title, fields, defaults, false, code + "\n%" + (count(fields) + 1) + "$s", dims, en, ar, ie, ia);
	}

	private static void cb(String title, String fields, String defaults, String cond, String en, String ar, String ie, String ia) {
		int n = count(fields);
		s.def(cat, col, title, fields, defaults, true, "if(" + cond + "){\n%" + (n + 1) + "$s\n} else {\n%" + (n + 2) + "$s\n}\n%" + (n + 3) + "$s", dims, en, ar, ie, ia);
	}

	/** A loop: {@code head} opens it, the blocks inside run for every turn (like repeatTimes: the "else" slot stays unused). */
	private static void loop(String title, String fields, String defaults, String head, String en, String ar, String ie, String ia) {
		int n = count(fields);
		s.def(cat, col, title, fields, defaults, true, head + "\n%" + (n + 1) + "$s\n}\n%" + (n + 3) + "$s", dims, en, ar, ie, ia);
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

		fd("tag", "tag", "الفئة");
		fd("list", "list", "القائمة");
		fd("map", "map", "القاموس");
		fd("item", "value", "القيمة");
		fd("position", "position", "الموضع");
		fd("key", "name", "الاسم");
		fd("amount", "amount", "المقدار");
		fd("distance", "distance", "المسافة");
		fd("strength", "strength", "القوة");
		fd("signal", "signal", "الإشارة");
		fd("state", "state", "الحالة");
		fd("rate", "times per second", "مرات في الثانية");
		fd("seed", "seed", "البذرة");
		fd("percent", "percent", "النسبة");
		fd("command", "command", "الأمر");
		fd("steps", "steps", "الخطوات");
		fd("descending", "biggest first", "الأكبر أولاً");

		// ---------------------------------------------------------------- Tags & Search
		cat(TAGS, 0xFF5E35B1, BOTH, "Tags & Search", "الفئات والبحث");
		st("addTag", "body(Body) tag", "current|\"enemy\"", K + "addTag(%1$s, " + str(2) + ");", "Add tag", "أضف فئة",
				"Gives the element a tag: any word you choose. Tags it starts with are in its \"Tags\" property (comma separated).",
				"يعطي العنصر فئة: أي كلمة تختارها. الفئات التي يبدأ بها في خاصية \"Tags\" (مفصولة بفواصل).");
		st("removeTag", "body(Body) tag", "current|\"enemy\"", K + "removeTag(%1$s, " + str(2) + ");", "Remove tag", "احذف فئة",
				"Takes a tag away from the element.", "يزيل فئة من العنصر.");
		cb("ifHasTag", "body(Body) tag", "current|\"enemy\"", K + "hasTag(%1$s, " + str(2) + ")", "If element has tag", "إذا كان للعنصر الفئة",
				"Runs the blocks inside when the element has the tag.", "ينفذ البلوكات بالداخل إذا كان للعنصر هذه الفئة.");
		loop("forEachTag", "tag var", "\"enemy\"|one",
				"for(Object __k_%2$s : " + K + "withTag(" + str(1) + ")){\n" + ITEM + " %2$s = " + K + "item(__k_%2$s);\nif(%2$s == null) continue;",
				"For each element with tag", "لكل عنصر من الفئة",
				"Runs the blocks inside once for every element that has the tag. The name you type holds the element of the turn.",
				"ينفذ البلوكات بالداخل مرة لكل عنصر له هذه الفئة. الاسم الذي تكتبه يحمل عنصر الدورة.");
		st("keepApart", "tag distance strength", "\"enemy\"|40|0.5", K + "keepApart(" + str(1) + ", " + f(2) + ", " + f(3) + ");",
				"Keep elements apart", "أبعد العناصر عن بعضها",
				"Pushes the elements with the tag away from each other until their centers are this far apart. Use it every step for crowds. Strength 0..1.",
				"يدفع عناصر الفئة بعيداً عن بعضها حتى تتباعد مراكزها بهذه المسافة. استخدمه كل خطوة للحشود. القوة من 0 إلى 1.");
		rp("___ has tag ___", K + "hasTag(%1$s, String.valueOf(%2$s))", 'b', "et", "___ له الفئة ___", "True when the element has the tag.", "صحيح إذا كان للعنصر هذه الفئة.");
		rp("tags of ___", K + "tagsOf(%1$s)", 't', "e", "فئات ___", "The element's tags as text, comma separated.", "فئات العنصر كنص مفصول بفواصل.");
		rp("count of tag ___", K + "count(String.valueOf(%1$s))", 'n', "t", "عدد عناصر الفئة ___", "How many elements have the tag now.", "كم عنصراً له هذه الفئة الآن.");
		rp("nearest ___ to ___ within ___", K + "nearestTo(%2$s, String.valueOf(%1$s), (float)(%3$s))", 'n', "ten", "أقرب ___ إلى ___ ضمن ___",
				"The closest element with the tag to an element, not farther than the distance (0 = any distance). Nothing found = no element.",
				"أقرب عنصر من الفئة إلى عنصر، ليس أبعد من المسافة (0 = أي مسافة). إن لم يوجد = لا عنصر.");
		rp("nearest ___ to point ___ ___ within ___", K + "nearest(String.valueOf(%1$s), (float)(%2$s), (float)(%3$s), (float)(%4$s), null)", 'n', "tnnn",
				"أقرب ___ إلى النقطة ___ ___ ضمن ___", "The closest element with the tag to a point.", "أقرب عنصر من الفئة إلى نقطة.");
		rp("elements with tag ___", K + "withTag(String.valueOf(%1$s))", 'n', "t", "عناصر الفئة ___", "A list of every element with the tag.", "قائمة بكل عناصر الفئة.");
		rp("elements ___ in circle ___ ___ radius ___", K + "inCircle(String.valueOf(%1$s), (float)(%2$s), (float)(%3$s), (float)(%4$s))", 'n', "tnnn",
				"عناصر ___ في دائرة ___ ___ نصف قطرها ___", "A list of the elements with the tag inside a circle, closest first.", "قائمة بعناصر الفئة داخل دائرة، الأقرب أولاً.");
		rp("elements ___ in box ___ ___ to ___ ___", K + "inRect(String.valueOf(%1$s), (float)(%2$s), (float)(%3$s), (float)(%4$s), (float)(%5$s))", 'n', "tnnnn",
				"عناصر ___ في مستطيل ___ ___ إلى ___ ___", "A list of the elements with the tag inside a rectangle given by two opposite corners.",
				"قائمة بعناصر الفئة داخل مستطيل يحدده ركنان متقابلان.");
		rp("elements ___ on line ___ ___ to ___ ___ width ___",
				K + "onLine(String.valueOf(%1$s), (float)(%2$s), (float)(%3$s), (float)(%4$s), (float)(%5$s), (float)(%6$s))", 'n', "tnnnnn",
				"عناصر ___ على الخط ___ ___ إلى ___ ___ بعرض ___", "A list of the elements with the tag near a straight line, from its start on.",
				"قائمة بعناصر الفئة القريبة من خط مستقيم، من بدايته.");
		rp("count of ___ in circle ___ ___ radius ___", K + "countInCircle(String.valueOf(%1$s), (float)(%2$s), (float)(%3$s), (float)(%4$s))", 'n', "tnnn",
				"عدد ___ في دائرة ___ ___ نصف قطرها ___", "How many elements with the tag are inside a circle.", "كم عنصراً من الفئة داخل دائرة.");

		// ---------------------------------------------------------------- Lists & Maps
		cat(LISTS, 0xFF00838F, BOTH, "Lists & Maps", "القوائم والقواميس");
		st("listNew", "var", "items", LIST + " %1$s = new " + LIST + "();", "New list", "قائمة جديدة",
				"Makes an empty list with the name you type (for this event). For a list the whole scene keeps, add a variable of type " + LIST + ".",
				"ينشئ قائمة فارغة بالاسم الذي تكتبه (لهذا الحدث). لقائمة يحتفظ بها المشهد أضف متغيراً من النوع " + LIST + ".");
		st("listAdd", "list item", "items|0", K + "listAdd(%1$s, %2$s);", "Add to list", "أضف إلى القائمة",
				"Adds a number, a text or an element at the end of the list.", "يضيف رقماً أو نصاً أو عنصراً في نهاية القائمة.");
		st("listInsert", "list position item", "items|1|0", K + "listInsert(%1$s, " + f(2) + ", %3$s);", "Insert in list at", "أدرج في القائمة عند",
				"Puts a value at a position (1 = first); the ones after it move down.", "يضع قيمة في موضع (1 = الأول) وتتحرك التي بعدها.");
		st("listSet", "list position item", "items|1|0", K + "listSet(%1$s, " + f(2) + ", %3$s);", "Replace in list at", "استبدل في القائمة عند",
				"Replaces the value at a position (1 = first).", "يستبدل القيمة في موضع (1 = الأول).");
		st("listRemove", "list item", "items|0", K + "listRemove(%1$s, %2$s);", "Remove from list", "احذف من القائمة",
				"Removes the first value equal to this one.", "يحذف أول قيمة تساوي هذه.");
		st("listRemoveAt", "list position", "items|1", K + "listRemoveAt(%1$s, " + f(2) + ");", "Remove from list at", "احذف من القائمة عند",
				"Removes the value at a position (1 = first).", "يحذف القيمة في موضع (1 = الأول).");
		st("listClear", "list", "items", K + "listClear(%1$s);", "Empty list", "أفرغ القائمة", "Removes everything from the list.", "يحذف كل ما في القائمة.");
		st("listSort", "list descending(Boolean)", "items|false", K + "listSort(%1$s, %2$s);", "Sort list", "رتّب القائمة",
				"Sorts numbers from small to big (or texts by alphabet); the other way when \"biggest first\" is true.",
				"يرتب الأرقام من الأصغر إلى الأكبر (أو النصوص أبجدياً)، والعكس إذا كان \"الأكبر أولاً\" صحيحاً.");
		st("listSortByDistance", "list x y", "items|0|0", K + "listSortByDistance(%1$s, " + f(2) + ", " + f(3) + ");", "Sort elements by distance", "رتّب العناصر حسب البعد",
				"Sorts a list of elements by how far they are from a point, closest first.", "يرتب قائمة عناصر حسب بعدها عن نقطة، الأقرب أولاً.");
		st("listShuffle", "list", "items", K + "listShuffle(%1$s);", "Shuffle list", "اخلط القائمة",
				"Puts the list in a random order (from the scene's seeded random numbers).", "يرتب القائمة عشوائياً (من الأرقام العشوائية ذات البذرة للمشهد).");
		loop("forEachIn", "list var", "items|one", "for(Object %2$s : " + K + "copy(%1$s)){", "For each value in list", "لكل قيمة في القائمة",
				"Runs the blocks inside once for every value of the list. The name you type holds the value of the turn (use \"element ___\" to use it as an element).",
				"ينفذ البلوكات بالداخل مرة لكل قيمة في القائمة. الاسم الذي تكتبه يحمل قيمة الدورة (استخدم \"العنصر ___\" لاستعمالها كعنصر).");
		rp("size of list ___", K + "listSize(%1$s)", 'n', "n", "حجم القائمة ___", "How many values the list holds.", "كم قيمة في القائمة.");
		rp("number ___ of list ___", K + "listNumber(%2$s, (float)(%1$s))", 'n', "nn", "الرقم ___ من القائمة ___", "The number at a position (1 = first).", "الرقم في موضع (1 = الأول).");
		rp("text ___ of list ___", K + "listText(%2$s, (float)(%1$s))", 't', "nn", "النص ___ من القائمة ___", "The text at a position (1 = first).", "النص في موضع (1 = الأول).");
		rp("element ___ of list ___", K + "listItem(%2$s, (float)(%1$s))", 'n', "nn", "العنصر ___ من القائمة ___", "The element at a position (1 = first).", "العنصر في موضع (1 = الأول).");
		rp("list ___ has ___", K + "listHas(%1$s, %2$s)", 'b', "nn", "القائمة ___ تحتوي ___", "True when the value is in the list.", "صحيح إذا كانت القيمة في القائمة.");
		rp("position of ___ in list ___", K + "listFind(%2$s, %1$s)", 'n', "nn", "موضع ___ في القائمة ___", "Where the value is (1 = first), 0 when it is not there.", "موضع القيمة (1 = الأول)، و0 إن لم توجد.");
		rp("element ___", K + "item(%1$s)", 'n', "n", "العنصر ___", "A value of a list or of \"for each\" as an element.", "قيمة من قائمة أو من \"لكل\" كعنصر.");
		rp("number ___", K + "number(%1$s)", 'n', "n", "الرقم ___", "A value of a list or of \"for each\" as a number.", "قيمة من قائمة أو من \"لكل\" كرقم.");
		rp("text ___", K + "text(%1$s)", 't', "n", "النص ___", "A value of a list or of \"for each\" as text.", "قيمة من قائمة أو من \"لكل\" كنص.");
		st("mapNew", "var", "stats", MAP + " %1$s = new " + MAP + "();", "New map", "قاموس جديد",
				"Makes an empty map (values under names) with the name you type. For a map the whole scene keeps, add a variable of type " + MAP + ".",
				"ينشئ قاموساً فارغاً (قيم تحت أسماء) بالاسم الذي تكتبه. لقاموس يحتفظ به المشهد أضف متغيراً من النوع " + MAP + ".");
		st("mapPut", "map key item", "stats|\"gold\"|0", K + "mapPut(%1$s, " + str(2) + ", %3$s);", "Put in map", "ضع في القاموس",
				"Stores a value under a name (the old value of that name is replaced).", "يخزن قيمة تحت اسم (القيمة القديمة لهذا الاسم تُستبدل).");
		st("mapAdd", "map key amount", "stats|\"gold\"|1", K + "mapAdd(%1$s, " + str(2) + ", " + f(3) + ");", "Change number in map by", "غيّر رقماً في القاموس بمقدار",
				"Adds to the number under a name (a name that is not there starts at 0).", "يضيف إلى الرقم تحت اسم (الاسم غير الموجود يبدأ من 0).");
		st("mapRemove", "map key", "stats|\"gold\"", K + "mapRemove(%1$s, " + str(2) + ");", "Remove from map", "احذف من القاموس", "Removes a name and its value.", "يحذف اسماً وقيمته.");
		st("mapClear", "map", "stats", K + "mapClear(%1$s);", "Empty map", "أفرغ القاموس", "Removes everything from the map.", "يحذف كل ما في القاموس.");
		rp("number ___ of map ___", K + "mapNumber(%2$s, String.valueOf(%1$s))", 'n', "tn", "الرقم ___ من القاموس ___", "The number stored under a name (0 when missing).", "الرقم المخزن تحت اسم (0 إن لم يوجد).");
		rp("text ___ of map ___", K + "mapText(%2$s, String.valueOf(%1$s))", 't', "tn", "النص ___ من القاموس ___", "The text stored under a name.", "النص المخزن تحت اسم.");
		rp("element ___ of map ___", K + "mapItem(%2$s, String.valueOf(%1$s))", 'n', "tn", "العنصر ___ من القاموس ___", "The element stored under a name.", "العنصر المخزن تحت اسم.");
		rp("map ___ has ___", K + "mapHas(%1$s, String.valueOf(%2$s))", 'b', "nt", "القاموس ___ فيه ___", "True when the name is in the map.", "صحيح إذا كان الاسم في القاموس.");
		rp("size of map ___", K + "mapSize(%1$s)", 'n', "n", "حجم القاموس ___", "How many names the map holds.", "كم اسماً في القاموس.");
		rp("names of map ___", K + "mapNames(%1$s)", 'n', "n", "أسماء القاموس ___", "The names of the map as a list.", "أسماء القاموس كقائمة.");

		// ---------------------------------------------------------------- Signals & States
		cat(SIGNALS, 0xFFD81B60, BOTH, "Signals & States", "الإشارات والحالات");
		st("sendSignal", "signal data", "\"alarm\"|\"\"", K + "send(" + str(1) + ", %2$s, null, null);", "Send signal", "أرسل إشارة",
				"Runs the scene event \"When a signal arrives\" with this name and data. Elements talk without knowing each other.",
				"يشغّل حدث المشهد \"عند وصول إشارة\" بهذا الاسم والبيانات. العناصر تتخاطب دون أن تعرف بعضها.");
		st("sendSignalTo", "body(Body) signal data", "current|\"hit\"|\"\"", K + "send(" + str(2) + ", %3$s, null, %1$s);", "Send signal to element", "أرسل إشارة إلى عنصر",
				"Like \"Send signal\", for one element: the event gets it as \"to\".", "مثل \"أرسل إشارة\" لكن لعنصر واحد: يصل للحدث في \"to\".");
		st("setState", "body(Body) state", "current|\"idle\"", K + "setState(%1$s, " + str(2) + ");", "Set state", "اضبط الحالة",
				"Gives the element a named state (\"idle\", \"walking\"...). The scene event \"When a state changes\" runs when it really changes.",
				"يعطي العنصر حالة مسماة (\"idle\"، \"walking\"...). حدث المشهد \"عند تغيّر حالة\" يعمل عندما تتغير فعلاً.");
		cb("ifState", "body(Body) state", "current|\"idle\"", K + "isState(%1$s, " + str(2) + ")", "If state is", "إذا كانت الحالة",
				"Runs the blocks inside when the element is in this state.", "ينفذ البلوكات بالداخل إذا كان العنصر في هذه الحالة.");
		rp("state of ___", K + "stateOf(%1$s)", 't', "e", "حالة ___", "The element's state (\"\" when it never got one).", "حالة العنصر (\"\" إن لم تُضبط).");
		rp("seconds ___ is in its state", K + "stateTime(%1$s)", 'n', "e", "ثواني ___ في حالته", "Seconds since the element entered its state.", "الثواني منذ دخل العنصر حالته.");

		// ---------------------------------------------------------------- Steps & Commands
		cat(STEPS, 0xFF6D4C41, BOTH, "Steps & Commands", "الخطوات والأوامر");
		st("setStepRate", "rate", "30", K + "setStepRate(" + f(1) + ");", "Set step rate", "اضبط معدل الخطوات",
				"The scene event \"Every fixed step\" runs this many times per second, whatever the phone's speed (0 = off). Put it in OnCreate.",
				"حدث المشهد \"كل خطوة ثابتة\" يعمل بهذا العدد في الثانية مهما كانت سرعة الهاتف (0 = إيقاف). ضعه في OnCreate.");
		st("setSeed", "seed", "1", K + "seed(" + f(1) + ");", "Set random seed", "اضبط بذرة العشوائية",
				"Starts the seeded random numbers from this seed: the same seed gives the same numbers again. Put it in OnCreate.",
				"يبدأ الأرقام العشوائية من هذه البذرة: نفس البذرة تعطي نفس الأرقام. ضعه في OnCreate.");
		cb("ifChance", "percent", "30", K + "chance(" + f(1) + ")", "If chance", "إذا تحقق الاحتمال",
				"Runs the blocks inside with this chance in percent (seeded random).", "ينفذ البلوكات بالداخل بهذه النسبة المئوية (عشوائية ببذرة).");
		st("sendCommand", "command data", "\"move\"|\"\"", K + "command(" + str(1) + ", %2$s);", "Send command", "أرسل أمراً",
				"Runs the scene event \"When a command runs\" on every phone in the same fixed step (a few steps later). Works alone too. Needs a step rate.",
				"يشغّل حدث المشهد \"عند تنفيذ أمر\" على كل الهواتف في نفس الخطوة الثابتة (بعد خطوات قليلة). يعمل بلا شبكة أيضاً. يحتاج معدل خطوات.");
		st("setCommandDelay", "steps", "3", K + "setCommandDelay(" + f(1) + ");", "Set command delay", "اضبط تأخير الأوامر",
				"Steps a command waits before it runs everywhere (3 is fine on Wi-Fi; raise it when commands arrive late).",
				"الخطوات التي ينتظرها الأمر قبل أن يُنفَّذ في كل مكان (3 مناسبة للواي فاي؛ ارفعها إذا تأخرت الأوامر).");
		st("checkSame", "value", "0", K + "checkSame(" + f(1) + ");", "Check same on every phone", "تحقق من التطابق على كل الهواتف",
				"Give a number that must be equal on every phone at this step (e.g. the sum of positions). \"When a phone is out of step\" runs when it differs.",
				"أعطِ رقماً يجب أن يتساوى على كل الهواتف في هذه الخطوة (مثل مجموع المواضع). \"عند خروج هاتف عن التطابق\" يعمل إذا اختلف.");
		rp("step number", K + "step()", 'n', "", "رقم الخطوة", "Number of the fixed step now (the first is 1).", "رقم الخطوة الثابتة الآن (الأولى 1).");
		rp("seconds of a step", K + "stepSeconds()", 'n', "", "ثواني الخطوة", "How long one fixed step lasts (1 / rate).", "مدة الخطوة الثابتة الواحدة (1 / المعدل).");
		rp("seeded random ___ to ___", K + "random((float)(%1$s), (float)(%2$s))", 'n', "nn", "عشوائي ببذرة من ___ إلى ___",
				"A random number between the two, the same on every phone that uses the same seed.", "رقم عشوائي بين الاثنين، يتطابق على كل هاتف يستخدم نفس البذرة.");
		rp("seeded random whole ___ to ___", K + "randomInt((float)(%1$s), (float)(%2$s))", 'n', "nn", "عشوائي صحيح ببذرة من ___ إلى ___",
				"A random whole number, both ends included.", "رقم عشوائي صحيح، الطرفان داخلان.");
		rp("gesture screen x", K + "gestureScreenX()", 'n', "", "x الإيماءة على الشاشة", "Where the last touch gesture was on the screen (px from the left).", "موضع آخر إيماءة لمس على الشاشة (بكسل من اليسار).");
		rp("gesture screen y", K + "gestureScreenY()", 'n', "", "y الإيماءة على الشاشة", "Where the last touch gesture was on the screen (px from the bottom).", "موضع آخر إيماءة لمس على الشاشة (بكسل من الأسفل).");
		rp("fingers on screen", K + "fingers()", 'n', "", "الأصابع على الشاشة", "How many fingers touch the screen now.", "كم إصبعاً يلمس الشاشة الآن.");
	}
}
