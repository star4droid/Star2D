## Star3D 0.6.0 Beta

### What's new

**Blocks Store**
- New tab in the Market, at the top above the search field: Projects | Blocks Store. Share your custom blocks (single blocks or whole sections) with a name, a description and an icon; others add them to their palette with one tap (blocks they already have are skipped). Stars, comments, Popular and Mine work as in the project store. The Block creator has a Blocks Store button too.

**World Builder**
- World Builder is part of the engine: open it from the build icon in the editor's top bar. Build a world with land, trees, houses, water and effects, and give its elements colliders (box, sphere, capsule or mesh).
- New 3D element "World": choose a world and it is shown in your scene as it is, with its ground and colliders for physics. Edit, Choose and New sit at the top of its properties; Edit opens World Builder and the scene shows the changes when you come back. Worlds are saved in the project's worlds folder and go into exported games.

**Shaders**
- Shader library: a button beside the Shader property of 3D elements opens 57 ready shaders from World Builder (Shatter, Evaporate, Glass and hologram, Fantasy), each with a picture and a description, with search. Choosing one copies it into the project's shaders folder, so it works in exported games and you can edit it. Tune it with Shader Params: amount, speed, tint.

**Editor**
- The block list draws each block with its real shape, and dragging a block shows it under your finger.
- UI holder: Edit, New and the chosen UI are at the top of its properties.
- 3D animations: a Play / Stop button above the Animation property previews the clip in the editor (it stops and returns to the rest pose when you select another element). The button beside Animation opens a folder browser that shows only .glb, .gltf and .animf files; pick one, then one of its clips, to play it on this element (same skeleton, for example Mixamo). It is saved in the new Animation Model property and works in games too.
- Anchor (pivot) for 3D elements: new Anchor X / Y / Z properties, the point the element turns and scales around (a door turns on its edge), in the editor, in games and in physics. The pencil above them opens the anchor editor: the camera glides to the element, three arrows move the anchor along the element's own axes, "Sides and center" sets left / center / right on each axis, "Bounds" keeps it inside the element (off by itself when the anchor was already outside), Done applies with one undo step and the element stays where it is. In 2D the same editor opens from the pencil beside Pivot (drag with one finger). The other bars are hidden while editing; it works in portrait and landscape.
- Create from prefab: new blocks (2D in Physics, 3D in 3D Objects) make a copy of a prefab of the project while the game runs, at x, y (2D) or x, y, z (3D), with its children, events and behaviors. The prefab is picked from a list of the project's prefabs; the root gets the name you give, the others NAME_child. The body script of a prefab element is not attached to these copies, and lights inside a prefab are skipped.
- Animation files (.animf): long press a .glb / .gltf in the Files panel, "Extract animations", tick one, several or all of its clips and save them next to the model (one file per clip, or all in one file). An .animf keeps working after the model it came from is deleted.
- 3D animations: a Play / Stop button above the Animation property previews the clip in the editor (it stops and returns to the rest pose when you select another element). The button beside Animation lists every .glb / .gltf model of the project; pick one, then one of its clips, to play it on this element (same skeleton, for example Mixamo). It is saved in the new Animation Model property and works in games too.
- Skybox image: the Sky Image setting of 3D scenes opens the image picker (enter folders, go back, thumbnails); choosing an image switches the sky to Image.
- No ads button in the editor's top bar (an "AD" icon, crossed out): watch one short video for one hour without ads, or see the other ways to support.
- Camera zoom: the Zoom property of the camera is "how much of the scene it shows": 1 = the normal view (the frame you see in the editor), 2 = twice as much (farther), 0.5 = twice as close. Changing it in the properties now changes the game view. New block "Set camera zoom" (1 = normal) and value "camera zoom"; the old "Set zoom" block keeps working and its description is corrected.
- Dialogs: every dialog fits the screen and scrolls when it is taller than the screen (UI selector, Game translations and others), and the bottom buttons are always visible (they were hidden behind the navigation bar in some dialogs, such as the light settings, until the keyboard opened).

**Home screen**
- The World Builder tile is replaced by "Support": community links (now including Telegram) and ways to support the engine.
- Community links use the icons of each platform.

**Fixes**
- Custom body: OnBodyCreated (and the body script's start) runs again. A custom body with the default points stopped the game while it was created; the points are now read safely, and a shape with fewer than 3 points uses the picture's rectangle.
- OnBodyCreated runs for the elements of the first scene of the game, too.
- OnBodyCreated ran twice for an element that has a body script; it runs once now.

### العربية
- **World Builder داخل المحرر:** أيقونة البناء في الشريط العلوي تفتحه. ابنِ عالماً بأرض وأشجار وبيوت وماء ومؤثرات، وأضف للعناصر كولايدر (صندوق، كرة، كبسولة، شبكة).
- **عنصر 3D جديد "عالم":** اختر عالماً فيظهر في المشهد كما هو، مع أرضه وكولايدراته للفيزياء. أزرار تعديل واختيار وجديد أعلى الخصائص، وتظهر التعديلات عند رجوعك من World Builder. العوالم تُحفظ في مجلد worlds بالمشروع وتدخل في الألعاب المصدّرة.
- **مكتبة شيدرات:** زر بجانب خاصية Shader يفتح 57 شيدر جاهز من World Builder (تحطّم، تبخّر، زجاج وهولوغرام، خيال وسحر) بصورة ووصف لكل واحد وبحث. الاختيار ينسخ الشيدر إلى مجلد shaders بالمشروع فيعمل في الألعاب المصدّرة ويمكن تعديله.
- قائمة البلوكات تعرض كل بلوك بشكله الحقيقي، والسحب يُظهره تحت إصبعك.
- UI Holder: أزرار تعديل وجديد والواجهة المختارة أعلى الخصائص.
- حركات 3D: زر تشغيل/إيقاف فوق خاصية Animation يعرض الحركة في المحرر (يتوقف ويرجع للوضع الأصلي عند اختيار عنصر آخر). الزر الجانبي يفتح متصفح مجلدات يعرض ملفات glb وgltf وanimf فقط، تختار ملفاً ثم حركة منه فتعمل على العنصر (بنفس الهيكل العظمي، مثل Mixamo)، وتعمل في الألعاب أيضاً.
- **نقطة الارتكاز (Anchor) لعناصر 3D:** خصائص Anchor X / Y / Z تحدد النقطة التي يدور ويتكبّر حولها العنصر (الباب يدور من جانبه)، في المحرر والألعاب والفيزياء. أيقونة القلم تفتح محرر الارتكاز: الكاميرا تنتقل بسلاسة للعنصر، وثلاثة أسهم تحرّك النقطة على محاور العنصر، و"الجوانب والمنتصف" لاختيار يسار/وسط/يمين لكل محور، و"داخل حدود العنصر" (يُطفأ وحده إذا كانت النقطة خارجها من قبل)، و"تم" يطبّق بخطوة تراجع واحدة والعنصر يبقى في مكانه. وفي 2D نفس المحرر من القلم بجانب Pivot. بقية الأشرطة تختفي أثناء التعديل، ويعمل بالوضعين الأفقي والعمودي.
- **إنشاء من prefab:** بلوكات جديدة (2D في Physics و3D في 3D Objects) تنشئ نسخة من prefab في المشروع أثناء اللعب عند x و y (أو x و y و z)، مع عناصره الفرعية وأحداثه وسلوكياته. تختار الـ prefab من قائمة، والعنصر الرئيسي يأخذ الاسم الذي تكتبه والبقية الاسم_الفرعي. سكربت الجسم لا يُرفق بهذه النسخ، والأضواء داخل الـ prefab لا تُنشأ.
- ملفات الحركة (‎.animf): ضغطة مطولة على ملف glb أو gltf في لوحة الملفات ثم "استخراج الحركات"، تختار حركة أو عدة حركات أو الكل وتُحفظ بجانب النموذج (ملف لكل حركة أو كلها في ملف واحد). ملف الحركة يبقى يعمل حتى لو حُذف النموذج.
- حركات 3D: زر تشغيل/إيقاف فوق خاصية Animation يعرض الحركة في المحرر (يتوقف ويرجع للوضع الأصلي عند اختيار عنصر آخر). الزر الجانبي يعرض كل نماذج glb وgltf في المشروع، تختار واحداً ثم حركة منه فتعمل على العنصر (بنفس الهيكل العظمي، مثل Mixamo)، وتعمل في الألعاب أيضاً.
- في الرئيسية صار "الدعم" بدل World Builder: روابط المجتمع (ومعها تلجرام) وطرق دعم المحرك، بأيقونات المنصات.
- **متجر البلوكات:** تبويب جديد في المتجر أعلى خانة البحث: المشاريع | متجر البلوكات. شارك بلوكاتك المخصصة (بلوكات منفردة أو أقساماً كاملة) مع اسم ووصف وأيقونة، ويضيفها الآخرون إلى لوحة البلوكات بضغطة (ويتم تخطي ما لديهم مسبقاً). النجوم والتعليقات و"الأشهر" و"مشاريعي" تعمل كما في متجر المشاريع، وفي صانع البلوكات زر لمتجر البلوكات أيضاً.
- صورة السماء (Skybox): إعداد Sky Image في مشاهد 3D يفتح منتقي الصور (الدخول للمجلدات والرجوع وصور مصغرة)، واختيار صورة يحوّل السماء إلى صورة.
- زر "بدون إعلانات" في الشريط العلوي للمحرر (أيقونة AD مشطوبة): شاهد فيديو قصيراً لساعة بدون إعلانات، أو اطّلع على طرق الدعم الأخرى.
- تقريب الكاميرا: خاصية Zoom للكاميرا تعني "كم تُظهر من المشهد": 1 = العرض الطبيعي (الإطار الذي تراه في المحرر)، 2 = ضعف المساحة (أبعد)، 0.5 = أقرب بمرتين. تغييرها من الخصائص صار يغيّر عرض اللعبة. بلوك جديد "اضبط تقريب الكاميرا" (1 = طبيعي) وقيمة "تقريب الكاميرا"، وبلوك "Set zoom" القديم يبقى يعمل مع تصحيح وصفه.
- النوافذ: كل نافذة تتسع للشاشة وتُمرَّر إذا كانت أطول منها (محدد الواجهات، ترجمات اللعبة وغيرها)، وأزرار الحفظ والإلغاء تظهر دائماً (كانت تختفي خلف شريط التنقل في بعض النوافذ مثل إعدادات الإضاءة حتى يظهر الكيبورد).
- إصلاح: حدث OnBodyCreated للعنصر المخصص (Custom) يعمل من جديد؛ العنصر بالنقاط الافتراضية كان يوقف اللعبة عند إنشائه، والآن تُقرأ النقاط بأمان، والشكل بأقل من 3 نقاط يأخذ مستطيل الصورة.
- إصلاح: OnBodyCreated يعمل لعناصر أول مشهد في اللعبة أيضاً.
- إصلاح: OnBodyCreated كان يُنفَّذ مرتين للعنصر الذي له سكربت جسم، والآن مرة واحدة.

## Star3D 0.5.9 Beta

### What's new

**3D editor**
- Camera preview: a camera button in the scene tools opens a small window that shows what a scene camera sees, updated live while you move the camera or change its properties. Tap its name to choose another camera, drag it anywhere, and drag an edge or a corner to resize it. It remembers its place, size and camera.
- A selected 3D element now always shows its three axes in select mode, even without a collider.
- Fixed the flickering stripes on 3D floors (Plane elements) and the shadow stripes far from the camera.
- Fixed a crash when adding a Camera View.

**Behaviors**
- A code button beside (i) in the behavior list shows the code of the behavior, with "Add as a new behavior" to copy it into your project and edit it.

**Events**
- Long press on Scene Script to delete it (Java or Najma), after a confirmation.

**Community**
- Pictures open full screen (they showed a black screen).
- "See more" appears on long posts.
- The keyboard no longer covers the comment box.

**Home screen**
- Projects, Learn and Templates are also buttons on the home screen.

**Export**
- A short ad before an APK export, with a 5 second countdown. If no ad loads you can wait again or export without an ad (no internet needed).

### العربية
- **محرر 3D:** معاينة الكاميرا، نافذة صغيرة تعرض ما تراه كاميرا المشهد وتتحدث مباشرة عند تحريكها أو تغيير خصائصها، مع قائمة لاختيار الكاميرا، وسحب لتحريكها وتغيير حجمها، وتحفظ مكانها وحجمها.
- العنصر 3D المحدد يُظهر محاوره الثلاثة في وضع التحديد حتى بلا كولايدر.
- إصلاح الخطوط المتقطعة على الأرضيات وخطوط الظلال البعيدة، وإصلاح انهيار إضافة Camera View.
- **السلوكيات:** زر الكود بجانب (i) يعرض كود السلوك، مع «إضافة كسلوك جديد» لنسخه إلى مشروعك وتعديله.
- **الأحداث:** الضغط المطوّل على Scene Script يحذفه بعد التأكيد (جافا أو نجمة).
- **المجتمع:** الصور تفتح بملء الشاشة، «عرض المزيد» للمنشورات الطويلة، والكيبورد لم يعد يغطي حقل التعليق.
- **الصفحة الرئيسية:** المشاريع والتعلّم والقوالب صارت أزرارًا في الصفحة الرئيسية.
- **التصدير:** إعلان قصير قبل تصدير APK بعدّ تنازلي 5 ثوانٍ، وإن لم يُحمَّل يمكنك الانتظار مجددًا أو التصدير بدون إعلان.

## Star3D 0.5.8 Beta

### What's new

**Community**
- A new Community section: post text and pictures, comment, and give stars. Comments work on posts and on Market games, with replies, editing ("edited" is shown) and deleting.
- Profiles with your picture, your name (unique, you can change it), the number of projects you shared and achievement badges (first upload, first post, first comment, Editor's Choice and more, some given by moderators).
- Tap a name anywhere (post, comment, Market) to open that person's profile, projects and posts.
- Mention one of your own Market projects with @ in a post; links in posts are highlighted and ask before opening.
- Pinned posts and "Editor's Choice" games appear in a strip at the top. Posts and the Market load more pages as you scroll.
- Notifications: comments on your posts and games (merged into one), replies, stars on your games, Editor's Choice. Read state is kept on your phone. Push notifications are ready, in your notification language (set from the app language; change it in Settings).
- Moderators (set by the site admin) can edit, delete and pin, give badges, and upload without limits. Report posts, comments, projects and people from the app.
- Market cards and pages show the author and the star and comment counts.

**Home screen**
- Redesigned Home tab with big buttons (AI Workspace, Market, Community, Notifications, Profile); the tabs and the top buttons are back, with the engine logo.
- The Learn page layout is fixed (badge and tag no longer squeezed).
- The engine is now called **Star3D**.

**3D**
- New particle effects element for 3D scenes (.p3d effects: billboards, motion stretch, orbit, gravity, curves), with editor preview, properties and blocks; a library of ready effects to pick from.

**Editor**
- Code editor "Format" button (one undo step).
- Zombie Cubes example, a Najma on/off switch in Settings, and Arabic names for elements and variables.

**Stability**
- Build: one lock for all builds, a separate build folder per project, D8 through its API, a "dx" option, safe loading of game code, newer ECJ (Java up to 16) as the default compiler.
- Logs are organized (editor, build, game, crash) and the app records why it was closed. Games save in their own storage; new block "clear saves".
- Export compiles first and shows the first error. Fixed native crashes when removing Box2D bodies inside callbacks.

### العربية
- **المجتمع:** منشورات بنصوص وصور، تعليقات وردود، نجوم على المنشورات وألعاب المتجر، تعديل وحذف التعليقات، ملفات شخصية بالصورة والاسم الفريد وعدد المشاريع والشارات (أول رفع، أول منشور، أول تعليق، اختيار المحررين وغيرها، وبعضها يمنحه المشرفون)، النقر على أي اسم لعرض ملفه، الإشارة إلى مشاريعك في المتجر بـ @، روابط مظللة تسأل قبل الفتح.
- **التثبيت واختيار المحررين:** منشورات وألعاب مميزة في شريط أعلى الصفحة، وتحميل المزيد عند التمرير.
- **الإشعارات:** تعليقات وردود ونجوم واختيار المحررين، مدمجة عند التكرار، والقراءة محفوظة على جهازك. الإشعارات الفورية جاهزة بلغة تُعيَّن من لغة التطبيق وتتغير من الإعدادات. إبلاغ عن المنشورات والتعليقات والمشاريع والأشخاص.
- **الصفحة الرئيسية:** تبويب رئيسي بأزرار كبيرة، عودة التبويبات والأزرار العلوية مع شعار المحرك، وإصلاح صفحة التعلّم. والمحرك الآن باسم **Star3D**.
- **3D:** عنصر جديد لمؤثرات الجسيمات ثلاثية الأبعاد مع معاينة وخصائص وبلوكات ومكتبة مؤثرات جاهزة.
- **المحرر:** زر تنسيق الكود، ومثال Zombie Cubes، ومفتاح تفعيل نجمة في الإعدادات، وأسماء عربية للعناصر والمتغيرات.
- **الثبات:** بناء أكثر استقرارًا، سجلات منظمة، حفظ منفصل للألعاب، تصدير يفحص الأخطاء أولًا، وإصلاح انهيارات Box2D.

## Star2D 0.5.7 Beta

### What's new

**Najma (نجمة): code your game in Arabic**
- A new way to write scripts: plain Arabic sentences such as "حرك نفسي يميناً بسرعة ٢٠٠" (move me right at speed 200). Easy to start with, complete enough for experienced developers.
- When you create an element script or a scene script you choose: Najma (Arabic) or Java. Both can live in the same project.
- Its own editor made for Arabic: colors, mistakes explained in Arabic as you type, and smart suggestions that know what comes next.
- A full guide inside the editor (the "؟" button): from "Hello world" to advanced topics, with more than 20 ready examples you can copy (player movement, coins, enemies, shooting, timers, saving the best score...).
- Games run exactly as fast as before and are not bigger.

**Path finding**
- New element "Path grid" (NAVGRID) in Add > Game systems, for 2D and 3D scenes: square or hexagon cells.
- Paint walls and slow ground (mud, water) on the canvas, or make walls from the static elements in one tap. Obstacles (doors, crates) are followed when they move and open their cells when they are destroyed.
- "Smart Chase" behaviors (2D and 3D): enemies run after the player along the shortest way, find a new way when a door closes, or run away.
- New variable type PathHolder: draw patrol paths on the canvas, or fill them with "Find path".
- 21 Navigation blocks (walk to, chase, flee, follow path, obstacles, cells...) and path events.

**Timeline**
- Timeline panel: keyframe animations of position, rotation, size, color, opacity, image, text and variables, for 2D and 3D elements.
- Record mode: move the playhead and change the element, keys are added by themselves. 10 transitions with a preview, markers, loop / ping-pong, relative timelines, play on another element (@self).
- Timeline blocks and quick Tween blocks (with delay, repeat and back-and-forth).

**Local multiplayer (Wi-Fi / hotspot)**
- New element "Network play" (NETWORK): rooms, max players, player template copied for each player, ready-made lobby.
- "Network" card on every element: the same on every phone, moved by the host or by a player.
- Network blocks: host, search, join, start for everybody, messages, spawn, ownership, and 20 value blocks; network events.

**Examples**
- Maze Chase: tap to walk, smart ghosts, a guard on a patrol path, a key that opens a door, and a hexagon maze.
- Wi-Fi Stars: lobby + arena, each phone moves its own ball, the host spawns the stars and counts the points.

### العربية
- **لغة نجمة، اكتب كود لعبتك بالعربية:** جمل عربية بسيطة مثل «حرك نفسي يميناً بسرعة ٢٠٠»، سهلة للمبتدئين وكاملة للمحترفين. عند إنشاء سكربت لعنصر أو مشهد تختار: نجمة (عربي) أو Java. لها محرر خاص بالعربية بألوان واقتراحات ذكية وأخطاء مشروحة بالعربية، وشرح كامل داخل المحرر (زر «؟») من «مرحباً بالعالم» حتى الاحتراف مع أكثر من ٢٠ مثالاً جاهزاً للنسخ. والألعاب تعمل بنفس السرعة والحجم.
- **إيجاد المسار:** عنصر شبكة المسارات (مربعة أو سداسية) لـ 2D و 3D، رسم الجدران والأرض البطيئة، عوائق متحركة، سلوك المطاردة الذكية، نوع متغير PathHolder لمسارات الدوريات، و21 بلوك ملاحة.
- **الخط الزمني:** تحريك بالإطارات المفتاحية مع وضع التسجيل، 10 انتقالات، علامات، تكرار وذهاب وإياب، وبلوكات Tween.
- **اللعب الجماعي عبر الواي فاي:** عنصر الشبكة، صالة انتظار جاهزة، بطاقة الشبكة لكل عنصر، وبلوكات وأحداث الشبكة.
- **أمثلة جديدة:** Maze Chase و Wi-Fi Stars.

## Star2D 0.5.6 Beta

### What's new

**Market (experimental)**
- Share your projects with everyone and download projects made by others.
- You can also share a "game only" version: people just play it, they can't open or copy your blocks and code.
- Browse as a grid or a list, update or delete what you shared, and edit its description and icon.
- If a project was made with a different version of the engine, you get a warning before downloading it.
- Up to 2 uploads per day.

**Ads**
- A small banner now appears on the projects screen and inside the editor.
- A short ad may appear after you close a project.
- You can watch a video to remove ads for 1 hour (Support page).
- No ads at all while your credit balance is $1 or more.

**Fixes**
- Fixed a crash when opening the editor ("Error reading file: files/skins/uiskin.json"): the app now has a second way to read its own files, and reports exactly what is wrong if it still fails.
- The APK is now signed in the old and the new way, so every installer accepts it (some said "not signed" or "package invalid").
- M2M Motion: if your model already has a skeleton, it is detected and used as it is (animations are moved onto it; bones are mapped automatically and you are told how many matched, or map them by hand). A button at the top switches between "build a new skeleton" and "use the model's skeleton". The Download button is now at the top of the animation list.
- Rig block: choose the skeleton standard (Mixamo, ActorCore, Unity, Unreal, VRM) and the "Other" type.
- The Mesh2Motion screen now fits phones and tablets.
- AI Workspace: model versions can be chosen, a 2x2 view for multi-angle results, easier wire connections, and nothing starts if your credits are not enough.

### العربية

**المتجر (تجريبي)**
- شارك مشاريعك مع الجميع ونزّل مشاريع صنعها الآخرون.
- يمكنك أيضاً مشاركة "اللعبة فقط": يلعبها الناس مباشرة، ولا يستطيعون فتحها أو نسخ البلوكات والكود.
- اعرض المشاريع كشبكة أو كقائمة، وحدّث أو احذف ما شاركته، وعدّل وصفه وأيقونته.
- إذا كان المشروع مصنوعاً بإصدار مختلف من المحرك يظهر لك تنبيه قبل التنزيل.
- حتى مشروعين في اليوم.

**الإعلانات**
- يظهر الآن شريط إعلان صغير في شاشة المشاريع وداخل المحرر.
- قد يظهر إعلان قصير بعد إغلاق مشروع.
- يمكنك مشاهدة فيديو لإزالة الإعلانات ساعة كاملة (من صفحة الدعم).
- لا إعلانات إطلاقاً ما دام رصيدك دولاراً واحداً أو أكثر.

**إصلاحات**
- إصلاح انهيار عند فتح المحرر (رسالة "Error reading file: files/skins/uiskin.json"): صار للتطبيق طريقة ثانية لقراءة ملفاته، ويذكر السبب بدقة إن فشلت.
- توقيع الـ APK صار بالطريقتين القديمة والجديدة ليقبله كل مثبّت (بعضها كان يقول "غير موقّع" أو "الحزمة غير صالحة").
- M2M Motion: إذا كان نموذجك يحتوي هيكلاً عظمياً يُكتشف تلقائياً ويُستخدم كما هو (تُنقل الأنيميشن عليه؛ تُربط العظام تلقائياً ويظهر لك عدد المربوط، أو اربطها يدوياً). زر في الأعلى يبدّل بين "بناء هيكل جديد" و"استخدام هيكل النموذج". وزر التنزيل صار في أعلى قائمة الأنيميشن.
- بلوكة Rig: اختيار معيار الهيكل (Mixamo وActorCore وUnity وUnreal وVRM) ونوع "أخرى".
- شاشة Mesh2Motion صارت تناسب الهواتف والأجهزة اللوحية.
- مساحة عمل الذكاء الاصطناعي: اختيار إصدار النموذج، وعرض 2×2 للنتائج من عدة زوايا، وتوصيل أسهل بين العناصر، ولا يبدأ شيء إذا كان رصيدك غير كافٍ.

## 🎉 Star2D 0.5.2 Beta — 3D

### English
**3D engine**
- 3D scenes next to 2D ones (choose 2D/3D for a new project or scene)
- Objects, primitives and GLB / glTF models (import from the Add panel), lights (point, spot, directional), shadows, sky, fog, water, terrain, post effects
- Bullet physics: colliders (box, sphere, capsule, mesh), triggers, rays, vehicles
- 35 ready 3D behaviors (car, first/third-person controllers, flashlight, path follower…) and 3D blocks (126 blocks + 80 values)
- Examples: City 3D, Horror House 3D, Endless Road 3D, Sea Dock 3D

**3D editor**
- Viewport with orbit camera, move / rotate / scale gizmos, pinch zoom from the current zoom
- Collider view and editor, 2D layer button, 3D view settings, per-element properties

**Export**
- New export dialog: game icon picker, clear fields, orientation, options, landscape layout, fully translated
- "Merge images into tilesets" fixed (merged images and animations now show correctly)
- "Phones only (ARM)" option for a smaller APK
- Overwriting an existing APK no longer breaks it

**Editor**
- Redesigned custom collider editor: tap to add points, drag to move, undo, portrait and landscape
- Many fixes; 6 languages (English, Arabic, French, Portuguese, Russian, Spanish)

### العربية
**محرك ثلاثي الأبعاد**
- مشاهد 3D بجانب مشاهد 2D (اختر 2D أو 3D عند إنشاء مشروع أو مشهد)
- عناصر وأشكال أساسية ومجسمات GLB / glTF (استيراد من لوحة الإضافة)، إضاءة (نقطية، كشاف، اتجاهية)، ظلال، سماء، ضباب، ماء، تضاريس، مؤثرات
- فيزياء Bullet: أشكال تصادم (صندوق، كرة، كبسولة، مجسم)، مناطق تفعيل، أشعة، سيارات
- 35 سلوكًا جاهزًا للـ 3D (سيارة، تحكم بمنظور أول وثالث، كشاف، تتبع مسار…) وبلوكات 3D (126 بلوك + 80 قيمة)
- أمثلة: المدينة 3D، بيت الرعب 3D، الطريق اللانهائي 3D، رصيف البحر 3D

**محرر 3D**
- عرض بكاميرا دوّارة، أدوات تحريك / تدوير / تحجيم، تكبير بإصبعين يبدأ من التكبير الحالي
- عرض وتعديل أشكال التصادم، زر طبقة 2D، إعدادات العرض، خصائص لكل عنصر

**التصدير**
- نافذة تصدير جديدة: اختيار أيقونة اللعبة، حقول واضحة، الاتجاه، خيارات، تصميم أفقي، مترجمة بالكامل
- إصلاح "دمج الصور في tilesets" (الصور والأنيميشن تظهر بشكل صحيح)
- خيار "للهواتف فقط (ARM)" لحجم أصغر
- الكتابة فوق ملف APK موجود لم تعد تفسده

**المحرر**
- محرر جديد للعنصر المخصص: المس لإضافة نقطة، اسحب للتحريك، تراجع، عمودي وأفقي
- إصلاحات كثيرة؛ 6 لغات (العربية، الإنجليزية، الفرنسية، البرتغالية، الروسية، الإسبانية)
