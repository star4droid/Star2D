## Star3D 0.6.8 Beta

### What's new

**Crashes and freezes reported on Google Play**
- The app no longer freezes ("isn't responding") while a model, a terrain or a collision mesh is being made: the screen keeps answering, and imported 3D models are read in the background with a progress window.
- The Properties panel is much lighter on slow phones: its fields are measured once and appear a few at a time.
- On phones that cannot draw the scene smoothly, the editor rests while nobody touches it, so its panels stay responsive. Fast phones and running games are not slowed down.
- Fixed: the crash "parameter must be a descendant of this view" with the keyboard open, closing the app before it finished opening, the update check without storage, the end of a tutorial above another screen, and slow starts.

**Export**
- A package name Android refuses (com.project.3dShooter: a part starts with a digit) is explained while you type, with a corrected name one tap away. Before, the APK was made but the phone said "problem parsing the package".
- Version names such as 0.10 stay as written, and quotes, &, < and ! in the game's name no longer break the APK.

**Games**
- "When created" runs once, when the whole scene is ready. In scenes opened with Open scene (and in projects without pictures) it ran before the other elements existed, and the camera position and zoom set there were lost. Blocks of a behavior (damage, start timer...) work there too.
- Changing an element's shape (circle, box, custom) keeps its size and is played with the new shape; undo brings everything back.
- The children of a hidden element keep colliding, like an element hidden by itself. Use Active to turn collisions off.
- Hidden 3D elements, lights and cameras keep running their events and behaviors.
- The blocks Set x and Set y no longer turn a rotated element.

**App**
- The app's code is less than half its old size, so the download is smaller.
- Fixed: the Play button always failed when "dx" was chosen as the dexer.

### العربية

**الأعطال والتجمّد التي أبلغ عنها Google Play**
- لا يتجمد التطبيق («لا يستجيب») أثناء تجهيز مجسم أو أرض أو شكل تصادم، ومجسمات 3D المستوردة تُقرأ في الخلفية مع نافذة تقدّم.
- لوحة الخصائص أخف كثيراً على الهواتف البطيئة.
- على الهواتف التي لا ترسم المشهد بسلاسة يرتاح المحرر عندما لا يلمسه أحد، فتبقى اللوحات سريعة. الهواتف السريعة والألعاب أثناء التشغيل لا تتأثر.
- إصلاح التعطل مع لوحة المفاتيح، وعند إغلاق التطبيق قبل اكتمال فتحه، وعند نهاية الدرس، وبطء البدء.

**التصدير**
- اسم الحزمة الذي يرفضه أندرويد (مثل com.project.3dShooter) يُشرح أثناء الكتابة مع اسم مصحح بضغطة واحدة.
- رقم الإصدار مثل 0.10 يبقى كما كُتب، والرموز في اسم اللعبة لا تكسر ملف APK.

**الألعاب**
- حدث «عند الإنشاء» يعمل مرة واحدة بعد اكتمال المشهد كله، ومكان الكاميرا وتقريبها المضبوطان فيه لا يضيعان، وبلوكات السلوكيات تعمل فيه.
- تغيير شكل العنصر (دائرة، مربع، مخصص) يحافظ على حجمه ويعمل في اللعبة بالشكل الجديد، والتراجع يعيد كل شيء.
- أبناء العنصر المخفي يبقى تصادمهم يعمل. استخدم Active لإيقاف التصادم.
- عناصر 3D المخفية تواصل أحداثها وسلوكياتها.

**التطبيق**
- حجم كود التطبيق صار أقل من النصف، فالتحميل أصغر.
- إصلاح: زر التشغيل كان يفشل دائماً عند اختيار «dx» كمحوّل للكود.

## Star3D 0.6.7 Beta

### What's new

**Realistic surfaces (PBR render mode)**
- Clear coat: a shiny clear layer over paint (car paint, varnished wood). Models that have it in their file use it by themselves; Properties Clear Coat + Clear Coat Roughness, block Set clear coat.
- Glass: see-through glass that bends what is behind it (Transmission + Refraction, block Make element glass). Car windows in glTF models now show the inside.
- Paint variants: models that come with several paints (glTF material variants) show them in the Paint Variant property; block Set paint variant changes them while playing.
- Screen reflection: an element can reflect what is on the screen (wet floors, polished cars), property Screen Reflection.

**Light**
- Light from the sky picture: with a sky image, elements are lit by that sky and reflect it, so they no longer look pasted onto the background (Sky Lighting, on by default).
- Sun from the sky picture: the sun comes from the brightest spot of the sky, so shadows match the picture (Sun From Sky).
- Softer shadow edges; cascaded shadows for big scenes (Cascaded Shadows); a soft dark patch on the ground under cars, characters and props (Contact Shadows).
- Mirror floors and elements with a shader now receive the sun's shadow.
- Reflection probes: a PROBE element in a room makes the shiny things around it reflect the room instead of the sky (block Refresh reflection probes).
- Baked lighting: Scene settings > Bake lighting works out once the shade in corners and the sun's shadows on the scenery that never moves. Saved in the project, free while playing.

**Camera (while playing)**
- HDR light with a film curve (HDR, Exposure), depth of field, motion blur, lens flare, sun rays (light shafts) and low height fog. Each has a scene setting and a block.


**Support points**
- Every rewarded ad you watch to the end now gives 10 support points. Spend them on a day without ads, an hour without ads, or an export without the ad wait (the Support points button in the editor's top bar).
- Your points balance is always in sight: a gold star with the number on the home screen and in the editor's top bar. Tap it to watch an ad or spend points.
- Signed in to SUDA3D, the points are kept on your account, so they follow you to another phone. Each ad is confirmed to the server by Google before its points are added, so the balance stays fair.

**Examples**
- Vehicle Physics looks new: the same five cars, garage and pedals, now on a long desert road with dunes, a ramp, many more coins, start / checkpoint / finish flags and a finish message, under a cloudy sky.
- 2D Starter Core looks new: the same gravity-flip idea (arrows, spikes, the box on a rope), restyled under a night sky, with a longer course, a goal and smoother controls. Its player script works with the current engine again.
- Platformer: the player now plays the walking animation while running and no longer bounces when landing.

**Behaviors**
- Platformer player: optional Walk animation, Idle image and Jump image; the behavior switches them by itself (running, standing, in the air).
- A win panel saved as hidden now appears when the level is won.
- Behavior events (onDone of Fade out...) can use the object's variables by name; each copy uses its own.
- Behaviors and events keep running while the element is hidden (a fade in can show it again).
- Fade in and Fade out together: Fade out with STAY now stays faded, Fade in shows a hidden element again.
- New blocks: Set parent, Detach from parent, value blocks "parent of" and "child of". In Java: getParentItem().

**Rate Star3D**
- Once, after you have worked in a project, a small window asks how you rate the engine; a star opens Google Play.
- Before downloading a project, game or blocks from the store, you are asked if you would like to watch an ad, never forced. If no ad is ready, the download simply starts.
- Fewer full-screen ads: one only when a project opens, and old ads are no longer shown or requested over and over.

**Export from inside the project**
- Export is now in the dock's + menu next to Settings, with the same form as the projects list (one shared form, so both always match). It fits portrait and landscape and saves the open scene before exporting.
- The Settings button left the top bar; Settings is in the + menu.

**Copied objects keep their own variables**
- Fixed: copies (clones) of an element shared one set of object variables, so bullets with a timer or a counter all used the same one. Each copy now has its own variables, starting from the element's initial values. Prefab elements with object variables work the same way.

**AI assistant**
- Save several API keys, each with a name and an endpoint (OpenRouter, Gemini, OpenCode Zen, NVIDIA NIM, or any OpenAI-compatible URL); pick one with a tap, edit or delete it.
- Two free trial keys (OpenRouter and OpenCode Zen) come ready, so you can try the assistant at once. OpenRouter starts on its Free Models Router; other endpoints pick a free model the first time.
- New NVIDIA NIM endpoint (integrate.api.nvidia.com).
- Every message has Copy, Delete and Resend; Resend removes the replies after it and asks again.

**Physics**
- New 2D scenes run physics in real time with a gravity strength of 800, so jumps feel right without extra blocks. Older scenes keep their settings.

**Fixes**
- Sounds were silent the second time a game was played in the editor.
- A .webp image could stop the project from loading.
- Renaming an element left its children behind (also after undo and redo).
- Car wheels set in a Car3D behavior now spin while driving.
- Drawing order (z): a new element starts at z 0 and a duplicate keeps the z of the original; z values are no longer renumbered.
- Duplicating an element copies the events of its behaviors too.
- Clearer build errors for an unknown variable (local vs object variable) and for getParent().
- Game code sees every method of PlayerItem (getParentItem, setTint with a Color...): an old copy of it hid the newer ones.
- Crash "No buffer allocated!" when a scene that was opened from another one closes itself (game -> game over -> game -> game over).
- Crash when a post's comments were opened and the screen was closed before the post loaded.
- Crashes reported on Google Play: touching the color slider of World Builder, an error in a collision event (now shown in the editor instead of closing the app), a scene that fails to load or start, painting a terrain, a file queued twice by the asset loader, the "Downloaded" message of the support chat after leaving it, a build finishing after the project was closed, and icons some devices cannot read on the support page.
- More Google Play crashes and freezes: an error inside a touch, key or 3D click event (now shown in the editor), a missing sound or font file, a wrong background color, games built by an older engine version (they are rebuilt once), selecting or moving an element right after loading, the animation editor list, very large block files, World Builder after returning to the app, the splash screen on some phones, and pop-ups opening after their screen closed. Importing a folder or large files no longer freezes the app, saving a 3D scene waits until you stop editing, and the app starts faster.
- Play while a project is still opening or importing no longer leaves the "Building your game" window stuck: it closes and says why. The window now has a Hide button (the build goes on, Play shows it again), and all its texts are translated.
- Logs button: a red number shows how many logs there are when a new one was written; it goes away when you open Logs. A new Send button sends the logs to the Star3D team.
- More crash fixes: frame buffers that can't be rebuilt after returning to the app (now made again instead of closing the app), the code editor's pop-ups opening after the screen closed, and memory running out with many stretched World Builder models. Freezes are now written quietly to logs/editor/freezes.txt to find their cause.

### العربية

**نقاط الدعم**
- كل إعلان بمكافأة تشاهده للنهاية يعطيك 10 نقاط دعم. استخدمها ليوم بدون إعلانات، أو ساعة بدون إعلانات، أو تصدير بدون انتظار الإعلان (زر نقاط الدعم في الشريط العلوي للمحرر).
- عند تسجيل الدخول إلى SUDA3D تُحفظ النقاط في حسابك وتنتقل معك لأي هاتف. والنقاط التي كسبتها بدون إنترنت أو قبل تسجيل الدخول تُضاف عند المزامنة.
- قبل تحميل مشروع أو لعبة أو بلوكات من المتجر يسألك المحرك إن كنت تودّ مشاهدة إعلان، بدون إجبار. وإن لم يجهز إعلان يبدأ التحميل مباشرة.
- إعلانات ملء الشاشة أقل: واحد فقط عند فتح المشروع.

**التصدير من داخل المشروع**
- التصدير صار في قائمة + بجانب الإعدادات، بنفس نموذج قائمة المشاريع (نموذج واحد مشترك فيتطابقان دائماً). يناسب الوضع العمودي والأفقي ويحفظ المشهد قبل التصدير.
- زر الإعدادات خرج من الشريط العلوي، والإعدادات الآن في قائمة +.

**النسخ تحتفظ بمتغيراتها**
- إصلاح: نسخ العنصر كانت تتشارك نفس متغيرات الكائن، فكل الرصاصات التي لها مؤقت أو عداد كانت تستخدم نفس المؤقت. الآن لكل نسخة متغيراتها الخاصة، تبدأ من القيم الأولية للعنصر. وعناصر البريفاب تعمل بنفس الطريقة.

**المساعد الذكي**
- احفظ عدة مفاتيح API، لكل مفتاح اسم وخادم (OpenRouter أو Gemini أو OpenCode Zen أو NVIDIA NIM أو أي رابط متوافق مع OpenAI)، واختر أحدها بلمسة، وعدّله أو احذفه.
- مفتاحان تجريبيان مجانيان (OpenRouter وOpenCode Zen) جاهزان لتجربة المساعد فوراً. OpenRouter يبدأ بموجّه الموديلات المجانية، والخوادم الأخرى تختار موديلاً مجانياً أول مرة.
- خادم جديد: NVIDIA NIM.
- لكل رسالة نسخ وحذف وإعادة إرسال، وإعادة الإرسال تحذف الردود التي بعدها وتسأل من جديد.

**الفيزياء**
- المشاهد ثنائية الأبعاد الجديدة تعمل بفيزياء بالزمن الحقيقي وجاذبية 800، فيكون القفز صحيحاً بدون بلوكات إضافية. المشاهد القديمة تبقى كما هي.

**إصلاحات**
- الأصوات كانت تختفي في المرة الثانية لتجربة اللعبة في المحرر.
- صورة ‎.webp كانت قد تمنع تحميل المشروع.
- إعادة تسمية عنصر كانت تفصل أبناءه عنه (وأيضاً بعد التراجع والإعادة).
- عجلات السيارة في سلوك Car3D تدور الآن أثناء القيادة.
- أحداث السلوكيات تستطيع استخدام متغيرات الكائن بأسمائها، وكل نسخة تستخدم متغيراتها.
- السلوكيات والأحداث تستمر في العمل والعنصر مخفي.
- الاختفاء التدريجي مع STAY يبقى مختفياً، والظهور التدريجي يُظهر العنصر المخفي.
- ترتيب الرسم (z): العنصر الجديد يبدأ من 0 والنسخة تحتفظ بقيمة الأصل، ولم تعد القيم يُعاد ترقيمها.
- نسخ عنصر ينسخ أحداث سلوكياته أيضاً.
- بلوكات جديدة: اجعل الأب، افصل عن الأب، وقيمتا "أب ___" و"الابن ___ من ___".
- كود اللعبة يرى كل دوال PlayerItem (مثل getParentItem)، كانت نسخة قديمة منه تخفي الدوال الجديدة.
- انهيار "No buffer allocated!" عند إغلاق مشهد فُتح من مشهد آخر (اللعب ← الخسارة ← اللعب ← الخسارة).
- انهيار عند فتح تعليقات منشور ثم إغلاق الشاشة قبل أن يكتمل تحميله.
- انهيارات من تقارير Google Play: شريط الألوان في محرر العالم، خطأ داخل حدث تصادم (يظهر الآن في المحرر بدل إغلاق التطبيق)، مشهد يفشل تحميله أو بدؤه، رسم التضاريس، ملف يُحمَّل مرتين، رسالة "تم التنزيل" في دردشة الدعم بعد الخروج منها، بناء ينتهي بعد إغلاق المشروع، وأيقونات لا تقرأها بعض الأجهزة في صفحة الدعم.
- انهيارات وتجمّدات أخرى من Google Play: خطأ داخل حدث لمس أو زر أو نقرة ثلاثية الأبعاد (يظهر الآن في المحرر)، ملف صوت أو خط مفقود، لون خلفية خاطئ، ألعاب بُنيت بإصدار أقدم من المحرك (يُعاد بناؤها مرة واحدة)، تحديد عنصر أو تحريكه بعد التحميل مباشرة، قائمة محرر الحركة، ملفات بلوكات كبيرة جداً، محرر العالم بعد العودة للتطبيق، شاشة البداية في بعض الهواتف، ونوافذ تُفتح بعد إغلاق شاشتها. استيراد مجلد أو ملفات كبيرة لم يعد يجمّد التطبيق، وحفظ المشهد ثلاثي الأبعاد ينتظر حتى تتوقف عن التعديل، والتطبيق يبدأ أسرع.
- الضغط على تشغيل أثناء فتح مشروع أو استيراده لم يعد يترك نافذة "تجهيز لعبتك" عالقة: تُغلق وتوضّح السبب. أصبح في النافذة زر إخفاء (الترجمة تستمر، وزر التشغيل يُظهرها مجدداً)، وكل نصوصها مترجمة.
- زر السجلات: رقم أحمر يوضح عدد السجلات عند إضافة سجل جديد، ويختفي عند فتح السجلات. وزر إرسال جديد يرسل السجلات لفريق Star3D.
- إصلاح انهيارات أخرى: إطارات الرسم التي تفشل إعادة بنائها بعد العودة للتطبيق (يُعاد إنشاؤها بدل إغلاق التطبيق)، نوافذ محرر الكود المنبثقة بعد إغلاق الشاشة، ونفاد الذاكرة مع نماذج كثيرة ممطوطة في محرر العالم. التجمّدات تُسجَّل الآن بصمت في logs/editor/freezes.txt لمعرفة سببها.

## Star3D 0.6.7 Beta

### What's new

**Reflections**
- Fixed: the floor mirror showed only the sky. Elements, cars and signs now reflect in it.
- A floor becomes a mirror just by choosing the mirror shader in its Properties; no block needed. It shows in the editor too.
- Wet street look for the mirror: long streaks of light like wet asphalt, moving ripples for water and rain, and a darker wet ground (Shader Params streak, ripple, wet).
- The mirror picture follows the graphics quality (smaller and every other frame on LOW).
- Textures on elements with a shader now keep their tiling (Texture Repeat).

**Glow (bloom)**
- A real glow around bright things: neon signs, lamps, lit windows, the sun on metal. Three new 3D scene settings: Bloom, Bloom Threshold and Bloom Radius, and a new block "Set glow (bloom)".
- Works with any screen effect, shows in the editor, and turns off on LOW graphics quality.

**Skies**
- 15 real sky pictures come with the engine (day, clouds, sunrise, sunset, overcast, mist, night stars, Milky Way, moon). Choosing a sky picture now offers "Choose from the project" or "Choose from the samples", shown as a grid of pictures; the chosen one is copied into the project.
- A new 3D project starts with a cloudy day sky and a steel floor that mirrors the cube.

### العربية

**الانعكاسات**
- إصلاح: مرآة الأرضية كانت تعكس السماء فقط. الآن تنعكس العناصر والسيارات واللافتات فيها.
- تصبح الأرضية مرآة بمجرد اختيار مظلل المرآة من خصائصها، بدون بلوك، وتظهر في المحرر أيضاً.
- مظهر الشارع المبلل للمرآة: تمدد الأضواء طولياً مثل الإسفلت المبلل، وتموج متحرك للماء والمطر، وغمق الأرض المبللة.
- صورة الانعكاس تتبع جودة الرسوميات (أصغر وكل إطارين مرة في الجودة المنخفضة).
- صور العناصر التي لها مظلل تحتفظ الآن بتكرارها.

**التوهج**
- توهج حقيقي حول الأشياء المضيئة: لافتات النيون والمصابيح والنوافذ المضاءة ولمعان الشمس على المعدن. ثلاثة إعدادات جديدة في المشهد ثلاثي الأبعاد للقوة والحد والانتشار، وبلوك جديد «اضبط التوهج».
- يعمل مع أي تأثير شاشة، ويظهر في المحرر، ويتوقف في جودة الرسوميات المنخفضة.

**السماء**
- 15 صورة سماء حقيقية مع المحرك (نهار وغيوم وشروق وغروب وغائم وضباب ونجوم ودرب التبانة وقمر). عند اختيار صورة للسماء يظهر خياران: «اختيار من المشروع» أو «اختيار من العينات» كشبكة صور، والصورة المختارة تُنسخ إلى المشروع.
- المشروع ثلاثي الأبعاد الجديد يبدأ بسماء نهار غائم وأرضية حديدية تعكس المكعب.

## Star3D 0.6.6 Beta

### What's new

**Select several elements**
- New "Select" choice in an element's menu (Elements list): a round check shows next to the eye of every row. Tap rows, or elements on the canvas (2D and 3D), to add or remove them; a bar shows how many are picked, with Move into..., Delete and Done.
- Move, turn and scale them together: turning and scaling go around the middle of the picked elements. What is inside a picked element follows it, and a picked child of a picked parent moves only once. Undo takes back the whole change in one step.
- Properties: the values the picked elements share are shown, the ones that differ are empty; a change goes to every picked element that has the property. With 2D and 3D elements together, place, turn and size only go to those of the same kind as the main one. Names stay each element's own. A new parent is given to the picked elements whose parent is not picked too; an element can't go inside itself or its own children.
- Events: editable only when the picked elements use the same Script; otherwise the element events are shown dimmed.

**Groups**
- Scaling a group (canvas handle or its width / height) scales what is inside it too, keeping each element's place in the group. One undo step.

**Contests**
- A new contest is published hidden: only moderators see it (with a Hidden tag) until one presses Show to users on its page. It can be hidden again the same way. Its games keep no contest tag in the store while it is hidden.

**Fixes**
- Behaviors: no more crash when moving or deleting a behavior right after another change (two delete confirmations open at once, for example).

### العربية

**تحديد عدة عناصر**
- خيار جديد «تحديد» في قائمة العنصر (قائمة العناصر): تظهر دائرة تحديد بجانب زر العين في كل صف. انقر الصفوف أو العناصر في المحرر (ثنائي وثلاثي الأبعاد) لإضافتها أو إزالتها، ويظهر شريط بعدد المحدد مع «نقل إلى» و«حذف» و«تم».
- تحريكها وتدويرها وتغيير حجمها معاً: التدوير والتحجيم حول منتصف العناصر المحددة. ما بداخل العنصر المحدد يتبعه، والابن المحدد مع أبيه المحدد يتحرك مرة واحدة فقط. التراجع يعيد التغيير كله بخطوة واحدة.
- الخصائص: تظهر القيم المشتركة بين العناصر المحددة، والمختلفة تظهر فارغة، وأي تغيير يُطبَّق على كل عنصر محدد يملك الخاصية. عند تحديد عناصر ثنائية وثلاثية الأبعاد معاً، الموضع والدوران والحجم تُطبَّق فقط على العناصر من نوع العنصر الرئيسي. الأسماء تبقى لكل عنصر. الأب الجديد يُعطى للعناصر المحددة التي أبوها غير محدد، ولا يمكن أن يدخل عنصر داخل نفسه أو داخل أبنائه.
- الأحداث: قابلة للتعديل فقط عندما تستخدم العناصر المحددة نفس السكربت، وإلا تظهر أحداث العناصر معطّلة.

**المجموعات**
- تغيير حجم مجموعة (من مقبض المحرر أو العرض والارتفاع) يغيّر حجم ما بداخلها أيضاً مع حفظ مكان كل عنصر فيها. خطوة تراجع واحدة.

**المسابقات**
- المسابقة الجديدة تُنشر مخفية: يراها المشرفون فقط (مع وسم «مخفية») حتى يضغط أحدهم «إظهار للمستخدمين» في صفحتها، ويمكن إخفاؤها مجدداً بنفس الطريقة. ألعابها لا تحمل وسم المسابقة في المتجر ما دامت مخفية.

**إصلاحات**
- السلوكيات: لا تعطّل عند تحريك سلوك أو حذفه بعد تغيير آخر مباشرة (مثل فتح نافذتي تأكيد حذف معاً).

## Star3D 0.6.5 Beta

### What's new

**Contests**
- A new Contests card on the home screen: live, upcoming, judging, finished and stopped contests with banners, prizes and a countdown on server time.
- Enter a published game, follow its state (pending, accepted, excluded) with notifications, withdraw while live. A contest page stays after the end: winners podium, ranking and all entries.
- Market: a "From contests" strip under Editor's Choice; contest games carry a trophy tag. Entries can't be edited or deleted while their contest is judged.
- Moderators create and edit contests (banner upload or link, colours, dates, prizes, games per person, saved payment methods), judge entries, end, stop with a reason, and announce results.
- Upload a new project right from the contest's game list: when the upload is done, it enters the contest.

**Market review**
- When review is turned on (admin site), new uploads wait for a moderator: Awaiting review / Not approved with the reason, with notifications.
- Moderators: a Review filter, play or download to test, approve, reject with a reason, or delete any entry from the app.
- Deleting a game, a contest or a post also deletes its pictures on the server.

**Live chat**
- A Live chat card: talk with the Star3D team, send pictures and a private project (kept 3 days), read ticks, pull to refresh. Moderators get an inbox.

**Profile and community**
- Every account has a short ID (tap to copy) and profile links: GitHub, X, Facebook, Telegram, WhatsApp, itch.io, Discord.
- Market collaborators: add people by ID; they show under the entry with See all.
- Centered stat cards, badges in a horizontal strip with details, and 18 new badges (contest participant and winner, artist, musician, modeler, coder, tester, mentor and more). The give-badge dialog shows icons.
- Menus of comments, posts and editor panels show an icon for each action. Lists refresh by pulling down.
- Pages are cached and asked again only when they changed, so the app makes fewer requests.

**3D editor**
- Children follow their parent in the editor: moving, turning or scaling a model or a camera with the gizmo carries the elements under it (one undo step).
- View gizmo: the X / Y / Z axes at the top right of the 3D view, turning live with the editor camera. Tap an axis to turn the camera smoothly to look along it (tap it again to see the other side); drag on it to turn the view. The axes button beside Camera preview hides or shows it.

**Export**
- Change the game icon: choose a picture from the project, or from the phone (gallery or files).

**Examples**
- The Platformer example is rebuilt: a long level with pits, moving platforms, a lift and a spring, slimes, a bee and a saw, 37 coins and 3 gems that all disappear when taken, health, a checkpoint and a goal flag.

**Game tools**
- New behaviors: Tags, States, Group Walker (each with a 3D twin) Camera Pan Touch 3D (free map camera: drag, pinch, twist) and Radial Cooldown (a clock-like wipe over buttons that recharge). New block category Game tools: for each element with tag, for each tagged element near, every fixed step, walk all with tag to point.
- Data tables: files data/NAME.csv read with blocks (number / text of a cell, rows), rows can inherit from another row. Show effect copy at point (3D): reused copies for many explosions and sparks.
- 3D drawing blocks: lines and glowing beams, rings and soft marks on the ground, a ring or a cheap round shadow under an element, trails behind moving elements. A paint canvas for fog of war. Kinds of ground on a Path grid (water, roads) with walkers limited to some of them.
- Batch drawing (3D): hundreds of copies of one model in very few draw calls, each with its own tint. Animated models too: the copies show the animation of their model element.
- Scene mirror (3D): a real reflection on one level surface (floor, wet street, calm lake) with the built-in shader mirror. Picture look: contrast, saturation, warmth and soft highlights for the whole 3D picture (block or Post Params).
- Shaders: values shared by every shader, built-in teamcolor and fogofwar shaders, and the paint canvas readable from shaders by place in the world.
- UI lists: one row of a UI holder repeated for every item, or filled from a data table.
- Data table editor: a .csv file opens as a grid (Files, Create, Data table), saved after every change. A new table starts empty or as a units table with example rows.
- States diagram: the States behavior shows its states as boxes with arrows for automatic changes (after some seconds, or on a signal sent with a new block). Drag the boxes, move the view with two fingers, pinch to zoom, and Show all; the places of the boxes are saved.
- Path grid painter: a Ground kind tool paints water, roads and other kinds (0 to 15) that Group Walker can be limited to; saved with the scene.
- AI assistants connected to the editor can send many steps in one call (faster building).
- Tags on elements, finding elements by place (in a circle, a rectangle, a box on the screen, the nearest one), element lists that drop destroyed elements, and rules that run at a fixed rate on every phone.
- Group movement over a Path grid: the whole group shares one search, keeps apart and settles around the target. State machines for elements (states inside states, rules, timers).
- AI assistants may now write game logic as code when it is longer than a few blocks.

**Fixes**
- Profile: the WhatsApp and Discord link icons now show (their drawings could not be read by Android); the join date is centered.
- Editor: the Quick guide button is removed (toolbar, Events panel and Settings).
- Editor settings: the drag direction choices no longer leave a big empty space.
- Bodies List: rows keep one width and stay aligned (they sometimes took different widths).
- 3D: elements placed under a camera now move and turn with it (a weapon or hands in front of the view, a model on the HUD); lights placed under a camera or a model follow it too.
- The crash dialog no longer opens when Android closed the app in the background to free memory (or when the phone's battery manager closed it): only real crashes (Java, native, app not responding) are shown. Those background closes are still written to logs/exits.txt.
- The UI Maker, Git pages and the comments sheet fill the screen again (no empty band above and below).
- No error message when a project is closed while the Properties panel is loading a picture.
- A game no longer freezes at loading when it looks for every element with a tag (the search walked a huge empty area).

### العربية

**المسابقات**
- بطاقة مسابقات جديدة في الصفحة الرئيسية: مسابقات جارية وقادمة وقيد التحكيم ومنتهية وموقوفة، مع بانرات وجوائز وعدّاد تنازلي بوقت الخادم.
- شارك بلعبة منشورة وتابع حالتها (قيد المراجعة، مقبولة، مستبعدة) مع إشعارات، واسحبها أثناء المسابقة. صفحة المسابقة تبقى بعد انتهائها: منصة الفائزين والترتيب وكل المشاركات.
- المتجر: شريط «من المسابقات» تحت اختيار المحرر، وألعاب المسابقات عليها شارة كأس. لا يمكن تعديل المشاركة أو حذفها أثناء التحكيم.
- المشرفون ينشئون المسابقات ويعدّلونها (رفع بانر أو رابط، ألوان، تواريخ، جوائز، عدد الألعاب للشخص، وسائل دفع محفوظة)، ويحكّمون المشاركات، وينهونها أو يوقفونها مع ذكر السبب، ويعلنون النتائج.
- رفع مشروع جديد مباشرة من قائمة اختيار اللعبة في المسابقة: بعد انتهاء الرفع يدخل المسابقة.

**مراجعة المتجر**
- عند تفعيل المراجعة (من الموقع) تنتظر المشاريع الجديدة موافقة مشرف: «بانتظار المراجعة» أو «لم تتم الموافقة» مع السبب، مع إشعارات.
- للمشرفين: فلتر «المراجعة»، وتجربة اللعبة أو تنزيلها، والموافقة، والرفض مع السبب، وحذف أي مشروع من التطبيق.
- حذف لعبة أو مسابقة أو منشور يحذف صوره من الخادم أيضاً.

**تواصل مباشر**
- بطاقة تواصل مباشر: تحدّث مع فريق Star3D وأرسل صوراً ومشروعاً خاصاً (يبقى 3 أيام)، مع علامات القراءة والسحب للتحديث. وللمشرفين صندوق محادثات.

**الملف الشخصي والمجتمع**
- لكل حساب معرّف قصير (انقره للنسخ) وروابط في الملف الشخصي: GitHub وX وFacebook وTelegram وWhatsApp وitch.io وDiscord.
- المتعاونون في المتجر: أضف أشخاصاً بمعرّفهم، ويظهرون تحت المشروع مع «عرض الكل».
- بطاقات الأرقام في الوسط، والشارات في شريط أفقي مع تفاصيلها، و18 شارة جديدة (مشارك وفائز في مسابقة، فنان، موسيقي، مصمم نماذج، مبرمج، مختبر، مرشد وغيرها). نافذة منح الشارة تظهر بأيقونات.
- قوائم التعليقات والمنشورات ولوحات المحرر تظهر بأيقونة لكل إجراء. القوائم تتحدث بالسحب للأسفل.
- الصفحات تُحفظ ولا تُطلب مرة أخرى إلا إذا تغيّرت، فيقل عدد الطلبات.

**المحرر ثلاثي الأبعاد**
- الأبناء تتبع الأب في المحرر: تحريك نموذج أو كاميرا أو تدويره أو تغيير حجمه بالمقابض يحرّك العناصر التي تحته معه (خطوة تراجع واحدة).
- محاور العرض: محاور X / Y / Z أعلى يمين العرض ثلاثي الأبعاد، تدور مباشرة مع كاميرا المحرر. انقر محوراً لتدور الكاميرا بسلاسة لتنظر من جهته (انقره مرة أخرى لترى الجهة المقابلة)، واسحب عليها لتدوير العرض. ظاهرة في الأصل، ويخفيها أو يظهرها زر المحاور بجانب زر معاينة الكاميرا.

**التصدير**
- تغيير أيقونة اللعبة: اختيار صورة من المشروع، أو من الهاتف (المعرض أو الملفات).

**الأمثلة**
- أُعيد بناء مثال لعبة المنصات: مرحلة طويلة فيها حفر ومنصات متحركة ومصعد ونابض، وسلايم ونحلة ومنشار، و37 عملة و3 جواهر تختفي كلها عند أخذها، مع صحة ونقطة حفظ وعلم نهاية.

**أدوات اللعبة**
- سلوكيات جديدة: الوسوم، والحالات، ومشي المجموعة (ولكل منها نسخة ثلاثية الأبعاد)، وكاميرا حرة للخرائط ثلاثية الأبعاد (سحب وقرص ولف)، وغطاء انتظار دائري للأزرار التي تُعاد شحنها. وفئة بلوكات جديدة «أدوات اللعبة»: لكل عنصر بالوسم، لكل عنصر موسوم قرب، عند كل خطوة ثابتة، سيِّر كل أصحاب الوسم إلى نقطة.
- جداول بيانات: ملفات data/NAME.csv تُقرأ بالبلوكات (رقم أو نص خانة، والصفوف)، ويمكن لصف أن يرث من صف آخر. وبلوك «أظهر نسخة مؤثر عند نقطة» (ثلاثي الأبعاد): نسخ يُعاد استخدامها لكثرة الانفجارات والشرر.
- بلوكات رسم ثلاثية الأبعاد: خطوط وأشعة متوهجة، وحلقات وعلامات ناعمة على الأرض، وحلقة أو ظل دائري رخيص تحت العنصر، وذيول خلف العناصر المتحركة. ولوحة رسم لضباب الحرب. وأنواع أرض على شبكة المسارات (ماء، طرق) مع مشاة محدودين ببعضها.
- الرسم بالجملة (ثلاثي الأبعاد): مئات النسخ من مجسم واحد بأوامر رسم قليلة جداً، ولكل نسخة لونها. ويعمل مع المجسمات المتحركة أيضاً: النسخ تعرض حركة عنصر المجسم.
- مرآة المشهد (ثلاثي الأبعاد): انعكاس حقيقي على سطح مستوٍ واحد (أرضية، شارع مبلل، بحيرة هادئة) بالمظلل الجاهز mirror. ومظهر الصورة: التباين والتشبع والدفء ونعومة الإضاءة العالية للصورة كلها (بلوك أو إعداد المشهد).
- المظللات: قيم مشتركة بين كل المظللات، ومظللان جاهزان للون الفريق وضباب الحرب، ولوحة الرسم تُقرأ من المظللات حسب المكان في العالم.
- قوائم الواجهة: صف واحد في حامل الواجهة يتكرر لكل عنصر، أو يُملأ من جدول بيانات.
- محرر جداول البيانات: ملف ‎.csv‏ يفتح كشبكة (الملفات، إنشاء، جدول بيانات) ويُحفظ بعد كل تغيير. الجدول الجديد يبدأ فارغاً أو جدول وحدات بصفوف مثال.
- مخطط الحالات: سلوك الحالات يعرض حالاته كصناديق بينها أسهم للتغييرات التلقائية (بعد ثوانٍ، أو عند إشارة تُرسل ببلوك جديد). اسحب الصناديق، وحرّك العرض بإصبعين، وكبّر وصغّر بالقرص، وزر «عرض الكل»؛ وتُحفظ أماكن الصناديق.
- رسام شبكة المسارات: أداة «نوع الأرض» ترسم الماء والطرق وأنواعاً أخرى (من 0 إلى 15) يمكن تقييد مشي المجموعة بها، وتُحفظ مع المشهد.
- مساعدو الذكاء الاصطناعي المتصلون بالمحرر يرسلون خطوات كثيرة في طلب واحد (بناء أسرع).
- وسوم للعناصر، وإيجاد العناصر حسب المكان (داخل دائرة أو مستطيل أو مربع على الشاشة، أو الأقرب)، وقوائم عناصر تحذف المدمَّر تلقائياً، وقواعد تعمل بمعدل ثابت على كل الهواتف.
- تحريك مجموعة على شبكة المسارات: المجموعة كلها تتشارك بحثاً واحداً وتتباعد وتستقر حول الهدف. وآلة حالات للعناصر (حالات داخل حالات، وقواعد، ومؤقتات).
- صار مسموحاً للذكاء الاصطناعي أن يكتب منطق اللعبة كوداً حين يكون أطول من بضعة بلوكات.

**إصلاحات**
- الملف الشخصي: أيقونتا روابط واتساب وديسكورد تظهران الآن (كان أندرويد لا يقرأ رسمهما)، وتاريخ الانضمام في الوسط.
- المحرر: إزالة زر الدليل السريع (شريط الأدوات ولوحة الأحداث والإعدادات).
- إعدادات المحرر: خيارات اتجاه السحب لم تعد تترك مساحة فارغة كبيرة.
- قائمة العناصر: الصفوف بعرض واحد ومحاذاة صحيحة (كانت أحياناً بعروض مختلفة).
- ثلاثي الأبعاد: العناصر الموضوعة تحت كاميرا صارت تتحرك وتدور معها (سلاح أو يدان أمام العرض، نموذج على الواجهة)، والأضواء الموضوعة تحت كاميرا أو نموذج تتبعه أيضاً.
- نافذة التحطم لم تعد تظهر عندما يغلق أندرويد التطبيق في الخلفية لتوفير الذاكرة (أو يغلقه مدير البطارية في الهاتف): تظهر فقط الأعطال الحقيقية (Java، أعطال native، وعدم الاستجابة). هذه الإغلاقات تبقى مسجّلة في logs/exits.txt.
- صانع الواجهات وصفحات Git ونافذة التعليقات تملأ الشاشة من جديد (بلا شريط فارغ أعلاها وأسفلها).
- لا تظهر رسالة خطأ عند إغلاق مشروع أثناء تحميل لوحة الخصائص لصورة.
- لم تعد اللعبة تتجمد عند التحميل حين تبحث عن كل العناصر التي تحمل وسماً (كان البحث يمر على مساحة فارغة ضخمة).

## Star3D 0.6.4 Beta

### What's new

**Accessibility (TalkBack)**
- When the app opens with TalkBack on, it asks once whether to turn on the help and navigation bubble. The bubble stays on top of every screen and opens: Describe this screen, Where am I?, Important buttons (press any button of the screen from a list), Go back, Find something, Ask the assistant, What just happened?, Game state (texts, element positions and variables of the running game) and Bubble settings. Settings > Help bubble turns it on or off.
- Blocks editor with TalkBack: every block and every value is read in script order (with "inside", "contains" and errors); double-tap a value to change it; actions move a block up or down, duplicate, delete or show its info; "Read the whole script" reads it all.
- Section titles are headings, tabs say which one is open, messages are spoken, unlabeled buttons get their names. Nothing changes when TalkBack is off.

**Ads in your games (AdMob)**
- Banner, interstitial, rewarded, rewarded interstitial and app open ads, with blocks to show them. Games without ads do not carry the ads code.

**Export**
- The export dialog comes first, the file picker after Export, with a new waiting dialog. The APK is made in the app's folder; the result offers Save to phone and Install.

**Events panel**
- Only the events that have blocks or code are listed. "Add event" opens a list of the other events, in sections with icons and descriptions, to add one or several. Custom scripts keep their own title and Add script button.

**Touch in games**
- A touch goes to what is drawn on top first, then to what is behind it. New property Intercept Touch (on by default) on elements and on the inner elements of UI holders: the element keeps the touch, nothing behind it gets it (the 3D world neither).

**Market**
- New cards: the picture on top with the kind on it, the author, and icons for downloads, stars, comments and size; the details screen shows them as tiles. Texts never get cut or squeezed.

**Crash reports**
- After a crash, the dialog has a Send button: the error goes to the developer with the time, app version, device, Android version, language, screen and memory (not your projects), with an optional note. Without internet it is sent later.

**Drag to change values**
- A drag icon beside x, y, rotation and the collider values in the Properties panel: drag it to change the value while the scene follows live; lifting the finger makes one undo step. Settings > Drag to change values: on / off, and up-down or left-right for portrait and for landscape (up-down by default).

**Community**
- Fresh look without changing the layout: rounded stars everywhere (stars of posts and games, profile, badges), Fluent icons for time and comments, the profile numbers as small tiles with icons.

**Editor**
- Block fields are translated in every language (frequency, ratio, text, velocity... and the fields of behavior blocks); in Arabic x / y / z read س / ص / ع.
- 3D camera preview: shows exactly what the camera will show, with the shape of the scene's screen; when the window is wider or taller, the sides are black.
- Files panel: Import offers "from the phone" or "from another project".
- Variables: drag a variable by its handle to reorder it.
- Logs open as an organized dialog; menus open above the item when there is more room there.
- Button Maker works in landscape.

**Fixes**
- Saving no longer crashes when the editor closes while the scene's code is being made.
- Image and sound pickers in custom scripts show the project's files again.
- UI holder buttons no longer stay small when the finger slides off them.
- An element added later no longer catches touches over an element drawn on top of it.
- The Properties panel no longer freezes on very long values.

## Star3D 0.6.1 Beta

### What's new

**Blocks Store**
- New tab in the Market, above the search field: Projects | Blocks Store.
- Share your custom blocks, single blocks or whole sections, with a name, a description and an icon.
- Others add them to their blocks palette with one tap (blocks they already have are skipped). Stars, comments, Popular and Mine work as in the project store, and the Block creator has a Blocks Store button.

**World Builder**
- World Builder is now part of the engine: open it from the build icon in the editor's top bar. Build worlds with land, trees, houses, water and effects, and give their elements colliders (box, sphere, capsule or mesh).
- New 3D element "World": shows a world in your scene with its ground and colliders. Edit, Choose and New are at the top of its properties, and the scene shows your changes when you come back from World Builder. Worlds go into exported games.

**3D**
- Shader library: a button beside the Shader property opens 57 ready shaders (Shatter, Evaporate, Glass and hologram, Fantasy) with pictures, descriptions and search. The chosen shader is copied into the project, so you can edit it and it works in exported games.
- Anchor (pivot): new Anchor X / Y / Z properties, the point an element turns and scales around (a door turns on its edge), with a visual anchor editor (arrows, sides and center, bounds, one undo step). In 2D it opens from the pencil beside Pivot.
- 3D animations: Play / Stop above the Animation property previews the clip in the editor. Play a clip from another .glb / .gltf / .animf with the same skeleton (for example Mixamo) through the new Animation Model property.
- Animation files (.animf): long press a .glb / .gltf in the Files panel, "Extract animations", and save one, several or all of its clips next to the model.
- Skybox image: Sky Image opens the image picker (enter folders, go back, thumbnails); choosing an image switches the sky to Image.

**New look**
- Editor dock: panels open as tabs on top of the canvas (at the bottom in portrait, at the side in landscape), and the scene keeps its full size; "+" opens another panel, ✕ closes a tab, the grip resizes the dock, and it can be minimized or maximized. The tools are a docked bar (portrait) or column (landscape). With every tab closed, the dock keeps its bar with "+".
- Editor icons from Fluent UI System Icons (MIT); the project menu and the file / folder menus show an icon for each item.
- Home cards come alive: floating book, cap and island, a swinging bell, drifting clouds, rising hearts, chat bubbles and twinkling stars; the characters were taken out of the pictures, and the "watch an ad" banner is taller.
- Projects, Templates, Learn and Settings pages: the engine icon and name fade out and a back button fades in at their place.
- New home screen: illustrated cards (Projects, Docs, Templates, Market, Community, Notifications, Support, Profile), a "Need help or have questions?" banner that opens the Community, a banner to watch a video that supports the engine, and wide AI Tools and Learn cards at the bottom. The page scrolls, and every label fits its card in every language.
- Projects list: colored rounded cards with a picture of the project on top, taken when you leave the project (a ready-made picture until then).
- Theme color: Settings > Theme color, 10 colors; buttons, selections and highlights follow it.
- Everything moves: buttons press in and spring back, dialogs grow in, panels slide in and out, screens rise in, lists and home tiles appear one after the other, text fields light up while you type.
- Exported games: a new loading screen (the game icon in a turning ring of light, the game name, a moving progress bar) and a new multiplayer lobby (dark rounded panel, the game dims behind it, rooms and players fade in).

**Documentation**
- Docs, next to AI Workspace on the home screen and next to Market on the Projects page: the whole Star3D documentation (guides and API reference) inside the engine. Download it once from GitHub, read it offline; the refresh button checks for a newer version and downloads it.

**Export**
- Exported games can vibrate the phone (the vibration permission is now in every game).
- Permissions: a new row in the export dialog opens a list of Android permissions with check boxes and a search field (or type any full permission name). The chosen ones come first next time and are saved with the project.

**Editor**
- Font property of a text: a Create button next to the chooser opens the Bitmap Font Editor, and Save sets the new font on the text. When the text already has a bitmap font the button says Edit and opens that font. The font chooser has a Create button too: it makes the font in the folder open in the chooser.
- Camera zoom: the camera's Zoom property is how much of the scene it shows: 1 = the normal view (the frame you see in the editor), 2 = twice as much (farther), 0.5 = twice as close. Changing it now really changes the game view. New block "Set camera zoom" (1 = normal) and value "camera zoom"; the old "Set zoom" block keeps working, with a corrected description.
- Create from prefab: new blocks make a copy of a prefab while the game runs, with its children, events and behaviors.
- Parent: the chooser shows the elements as a tree (scrolls both ways, with search), without the element itself or anything inside it, and lists the parts of imported 3D models under their element, so an element can hang on one part of a model.
- Color picker: in landscape the picker and the ready colors sit side by side, and the dialog scrolls when the screen is short.
- Dialogs fit the screen and scroll when they are taller (UI selector, Game translations and others; also dialogs that the system had already cut to the screen), and their buttons are always visible (they were hidden behind the navigation bar in some dialogs, such as the light settings).
- No ads button in the editor's top bar: one short video = one hour without ads, or see the other ways to support.
- The block list draws each block with its real shape. UI holder: Edit, New and the chosen UI are at the top of its properties.
- Home screen: the tab bar at the top is gone (the home tiles open every page; Back or the logo returns home). "Support" with community links (now including Telegram and the Star3D Facebook page) and platform icons. "Watch a video" is the first row of the community list (Support and Donate pages).

**Fixes**
- Scenes with a Camera View element open again (they stopped loading with "duplicate key: rotation").
- Event code that uses current, event or body2 inside an inner block (a timer, "after N seconds"...) now builds with javac and the dx dex builder too (they need these names final).
- A body script of a scene whose name has capital letters no longer fails with "package com.star4droid.Game.Scripts.<scene> does not exist": the engine uses the package the script file declares.
- Timeline panel on phones: the time no longer breaks into one letter per line. In a narrow panel (portrait, or the side panel in landscape) the time, and if needed undo, redo and settings, move to a second row, so no button is cut off. The duration and loop chips show their full text. The time shows the end of a play (it could stay on an earlier time with the pause button still on).
- Undo and redo of deleting or adding 3D elements (cube, plane, model, light, camera) work again, also after the scene was closed and opened; before, they showed "Undo Error" and did nothing.
- Custom body: OnBodyCreated and its body script work again (the default points stopped the game when the body was created).
- OnBodyCreated runs for the elements of the first scene of the game too, and runs once (not twice) for an element with a body script.
- Support page (and the Donate page): no longer closes the app when it opens (the WhatsApp and Discord icons could not be read by Android).
- 3D models: .glb / .gltf files with an emissive color (for example from obj2gltf) load again; they showed a cube instead of the model.
- 3D editor camera preview: the picture shows inside its window again (it was drawn in the bottom left corner of the screen and the window stayed black).

### العربية

**متجر البلوكات**
- تبويب جديد في المتجر أعلى خانة البحث: المشاريع | متجر البلوكات.
- شارك بلوكاتك المخصصة، بلوكات منفردة أو أقساماً كاملة، مع اسم ووصف وأيقونة.
- يضيفها الآخرون إلى لوحة البلوكات بضغطة واحدة (ويُتخطّى ما لديهم مسبقاً). النجوم والتعليقات و"الأشهر" و"مشاريعي" تعمل كما في متجر المشاريع، وفي صانع البلوكات زر لمتجر البلوكات.

**World Builder**
- World Builder صار جزءاً من المحرك: افتحه من أيقونة البناء في الشريط العلوي. ابنِ عوالم بأرض وأشجار وبيوت وماء ومؤثرات، وأضف للعناصر كولايدر (صندوق، كرة، كبسولة، شبكة).
- عنصر 3D جديد "عالم": يعرض العالم في المشهد مع أرضه وكولايدراته. أزرار تعديل واختيار وجديد أعلى الخصائص، وتظهر تعديلاتك عند الرجوع من World Builder. العوالم تدخل في الألعاب المصدّرة.

**3D**
- مكتبة شيدرات: زر بجانب خاصية Shader يفتح 57 شيدر جاهز (تحطّم، تبخّر، زجاج وهولوغرام، خيال) بصور ووصف وبحث. الشيدر المختار يُنسخ إلى المشروع فيمكن تعديله ويعمل في الألعاب المصدّرة.
- نقطة الارتكاز (Anchor): خصائص Anchor X / Y / Z تحدد النقطة التي يدور ويتكبّر حولها العنصر (الباب يدور من جانبه)، مع محرر مرئي (أسهم، الجوانب والمنتصف، داخل الحدود، خطوة تراجع واحدة). وفي 2D يفتح من القلم بجانب Pivot.
- حركات 3D: زر تشغيل/إيقاف فوق خاصية Animation يعرض الحركة في المحرر، ويمكن تشغيل حركة من ملف glb أو gltf أو animf آخر بنفس الهيكل العظمي (مثل Mixamo) عبر خاصية Animation Model الجديدة.
- ملفات الحركة (‎.animf): ضغطة مطولة على glb أو gltf في لوحة الملفات ثم "استخراج الحركات"، واحفظ حركة أو عدة حركات أو الكل بجانب النموذج.
- صورة السماء: إعداد Sky Image يفتح منتقي الصور (الدخول للمجلدات والرجوع وصور مصغرة)، واختيار صورة يحوّل السماء إلى صورة.

**شكل جديد**
- لوحات المحرر مثبتة: تُفتح اللوحات كتبويبات فوق المشهد (في الأسفل بالوضع العمودي، وعلى الجانب بالأفقي) ويبقى المشهد بحجمه الكامل. زر "+" يفتح لوحة أخرى، و✕ يغلق التبويب، والمقبض يغيّر الحجم، ويمكن تصغيرها أو تكبيرها. الأدوات في شريط مثبت (عمودي) أو عمود (أفقي)، وعند إغلاق كل التبويبات يبقى شريطها مع زر "+".
- أيقونات المحرر من Fluent UI System Icons (رخصة MIT)، وقائمة المشروع وقوائم الملفات والمجلدات تظهر بأيقونة لكل خيار.
- بطاقات الرئيسية صارت حية: كتاب وقبعة وجزيرة تطفو، جرس يتأرجح، غيوم تتحرك، قلوب تصعد، فقاعات محادثة ونجوم تلمع. أُزيلت الشخصيات من الصور، وصار بنر مشاهدة الإعلان أطول.
- صفحات المشاريع والقوالب والتعلم والإعدادات: أيقونة المحرك واسمه يختفيان بتلاشٍ ويظهر زر رجوع مكانهما.
- شاشة رئيسية جديدة: بطاقات مرسومة (المشاريع، التوثيق، القوالب، المتجر، المجتمع، الإشعارات، الدعم، الملف الشخصي)، وبنر "محتاج مساعدة أو لديك أسئلة؟" يفتح المجتمع، وبنر لمشاهدة فيديو يدعم المحرك، وبطاقتان عريضتان بالأسفل لأدوات الذكاء الاصطناعي والتعلم. الصفحة تتحرك بالسحب، وكل عنوان يبقى داخل بطاقته بكل اللغات.
- قائمة المشاريع: بطاقات ملونة مستديرة في أعلاها صورة المشروع، تُلتقط عند الخروج منه (وصورة جاهزة حتى ذلك الحين).
- لون الثيم: الإعدادات > Theme color، 10 ألوان، والأزرار والتحديدات والإبرازات تتبعه.
- كل شيء يتحرك: الأزرار تنضغط وترتد، النوافذ تكبر عند ظهورها، اللوحات تنزلق للداخل والخارج، الشاشات تصعد، القوائم وبطاقات الرئيسية تظهر متتابعة، والحقول يضيء إطارها عند الكتابة.
- الألعاب المصدّرة: شاشة تحميل جديدة (أيقونة اللعبة في حلقة ضوء تدور، اسم اللعبة، شريط تحميل متحرك) وشاشة multiplayer جديدة (لوحة داكنة مستديرة، تعتيم اللعبة خلفها، الغرف واللاعبون يظهرون بتلاشٍ).

**التوثيق**
- زر "التوثيق" بجانب AI Workspace في الشاشة الرئيسية وبجانب الماركت في صفحة المشاريع: توثيق Star3D كاملاً (الشروحات ومرجع الـ API) داخل المحرك. يُحمّل مرة واحدة من GitHub ويُقرأ بلا إنترنت، وزر التحديث يتحقق من وجود إصدار أحدث ويحمّله.

**التصدير**
- الألعاب المصدّرة تستطيع تشغيل الاهتزاز (إذن الاهتزاز صار في كل لعبة).
- الأذونات: خيار جديد في نافذة التصدير يفتح قائمة أذونات أندرويد مع مربعات اختيار وحقل بحث (أو اكتب اسم أي إذن كاملاً). الأذونات المختارة تظهر أولاً في المرة التالية وتُحفظ مع المشروع.

**المحرر**
- خاصية Font للنص: زر "إنشاء" بجانب زر الاختيار يفتح محرر الخط النقطي، وعند الحفظ يُعيَّن الخط الجديد للنص مباشرة. إذا كان للنص خط نقطي يصير الزر "تعديل" ويفتح ذلك الخط. ونافذة اختيار الخط فيها زر "إنشاء" أيضاً، يُنشئ الخط في المجلد المفتوح فيها.
- تقريب الكاميرا: خاصية Zoom تعني كم تُظهر الكاميرا من المشهد: 1 = العرض الطبيعي (الإطار الذي تراه في المحرر)، 2 = ضعف المساحة (أبعد)، 0.5 = أقرب بمرتين. تغييرها صار يغيّر عرض اللعبة فعلاً. بلوك جديد "اضبط تقريب الكاميرا" (1 = طبيعي) وقيمة "تقريب الكاميرا"، وبلوك "Set zoom" القديم يبقى يعمل مع تصحيح وصفه.
- إنشاء من prefab: بلوكات جديدة تنشئ نسخة من prefab أثناء اللعب مع عناصره الفرعية وأحداثه وسلوكياته.
- اختيار الأب (Parent): العناصر تظهر كشجرة (تُسحب أفقياً وعمودياً، مع بحث)، بدون العنصر نفسه أو ما بداخله، وأجزاء نماذج 3D المستوردة تظهر تحت عنصرها، فيمكن تعليق عنصر على جزء من النموذج.
- منتقي الألوان: في الوضع الأفقي المنتقي والألوان الجاهزة جنباً إلى جنب، والنافذة تُسحب عندما تكون الشاشة قصيرة.
- النوافذ تتسع للشاشة وتُمرَّر إذا كانت أطول (محدد الواجهات وترجمات اللعبة وغيرها)، وأزرارها ظاهرة دائماً (كانت تختفي خلف شريط التنقل في بعض النوافذ مثل إعدادات الإضاءة).
- زر "بدون إعلانات" في الشريط العلوي: فيديو قصير = ساعة بدون إعلانات، أو طرق الدعم الأخرى.
- قائمة البلوكات تعرض كل بلوك بشكله الحقيقي. UI Holder: تعديل وجديد والواجهة المختارة أعلى الخصائص.
- الرئيسية: "الدعم" بروابط المجتمع (ومعها تلجرام وصفحة Star3D على فيسبوك) وأيقونات المنصات، و"شاهد فيديو" أول صف في قائمة المجتمع (صفحتا الدعم والتبرع).

**إصلاحات**
- المشاهد التي فيها عنصر Camera View تُفتح من جديد (كانت تتوقف عن التحميل بخطأ "duplicate key: rotation").
- كود الأحداث الذي يستخدم current أو event أو body2 داخل بلوك داخلي (مؤقت، "بعد N ثانية"...) صار يُبنى أيضاً مع javac و dx (يحتاجان هذه الأسماء final).
- سكربت العنصر في مشهد اسمه فيه أحرف كبيرة لم يعد يفشل بخطأ "package com.star4droid.Game.Scripts.<scene> does not exist": المحرك يستخدم الحزمة المكتوبة في ملف السكربت نفسه.
- لوحة Timeline على الهاتف: الوقت لم يعد ينكسر حرفاً في كل سطر. في اللوحة الضيقة (عمودياً، أو اللوحة الجانبية أفقياً) ينتقل الوقت، وعند الحاجة التراجع والإعادة والإعدادات، إلى صف ثانٍ فلا يُقطع أي زر، وخانتا المدة والتكرار تظهران كاملتين. والوقت يُظهر نهاية التشغيل (كان قد يبقى على وقت سابق وزر الإيقاف ظاهر).
- التراجع والإعادة عند حذف أو إضافة عناصر 3D (مكعب، أرضية، نموذج، إضاءة، كاميرا) يعملان من جديد، حتى بعد إغلاق المشهد وفتحه؛ كانا يظهران "Undo Error" ولا يفعلان شيئاً.
- العنصر المخصص (Custom): OnBodyCreated وسكربت الجسم يعملان من جديد (النقاط الافتراضية كانت توقف اللعبة عند إنشاء العنصر).
- OnBodyCreated يعمل لعناصر أول مشهد في اللعبة أيضاً، ويُنفَّذ مرة واحدة (لا مرتين) للعنصر الذي له سكربت جسم.
- صفحة الدعم (وصفحة التبرع): لم تعد تُغلق التطبيق عند فتحها (أيقونتا واتساب وديسكورد لم يكن أندرويد يستطيع قراءتهما).
- نماذج 3D: ملفات glb وgltf التي فيها لون توهج (Emissive، مثل ملفات obj2gltf) تُحمَّل من جديد؛ كانت تظهر مكعباً بدل النموذج.
- معاينة الكاميرا في محرر 3D: الصورة تظهر داخل نافذتها من جديد (كانت تُرسم في الزاوية السفلية اليسرى من الشاشة والنافذة سوداء).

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
