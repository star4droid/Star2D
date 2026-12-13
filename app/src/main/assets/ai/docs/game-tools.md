# Game tools: tags, finding elements, lists, fixed step, group movement, states

Three ways in, pick the lightest that does the job:
- **Behaviors** (no code; blocks and events come with them): **Tags** / **Tags 3D** (labels + blocks add / remove / has tag, count with tag nearby, nearest with tag, distance to it), **States** / **States 3D** (named states; events `onStateStart(state)`, `onStateUpdate(state)`, `onStateEnd(state)`; blocks go to state, go to state after, state is, current state, time in state), **Group Walker** / **Group Walker 3D** (walk with the group to x y / to element, stop; events `onArrive`, `onCannotReach`), **Camera Pan Touch 3D** (free map camera: drag, pinch, twist, limits; events `onTap(x, y)`, `onPanStart`, `onPanEnd`), **Radial Cooldown** (2D / UI: clock-like wipe over a button; blocks start cooldown, stop cooldown, set covered part; event `onCooldownEnd`).
- **Blocks**, category *Game tools*: C-blocks `forEachTag` (tag, each), `forEachNear` (element, distance, tag, each) and `fixedStep` (rate); `groupWalkTag` (tag, x, y, speed, grid); values *count with tag*, *nearest element to ___ with tag ___*, *___ has tag ___*. Inside a for-each, the field `each` (default `it`) is the element of the turn.
- **Java** of `com.star4droid.template.game` (scene / body scripts and raw-Java events), below. Import the package or write the full name. Elements are the scene fields (`player`, `enemy1`).

## Tags
Free labels, several per element, up to 63 names per game. Set them in `OnCreate`:
```java
Tags.add(enemy1, "enemy");            Tags.add(boss, "enemy,boss");
Tags.has(boss, "boss")                // true
Tags.remove(boss, "boss");
PlayerItem copy = enemy1.getClone("enemy2"); Tags.copy(enemy1, copy);   // clones do not inherit tags
```

## Finding elements (Query)
Units are the editor's: px between element centers in 2D, meters on the ground (x / z) in 3D. Only tagged, living elements are found. The index is rebuilt once per frame on the first call.
```java
ItemList all = Query.withTag("enemy");                 int n = Query.count("enemy");
PlayerItem t = Query.nearest(player, "enemy");          // null when none
PlayerItem t2 = Query.nearest(player, "enemy", 300);    // only within 300 px (2D) / 300 m (3D)
ItemList close = Query.around(tower, 250, "enemy");     // without the tower itself
ItemList a = Query.inCircle(x, y, 200, "coin");         // 2D point
ItemList b = Query.inCircle3D(x, z, 12, "unit");        // 3D ground point
ItemList c = Query.inRect(x1, y1, x2, y2, "unit");      // 2D world rectangle
ItemList sel = Query.inScreenRect(sx1, sy1, sx2, sy2, "unit"); // 3D: drawn inside a screen rectangle (selection box)
Query.setCellSize(128, 8);  // optional: about your usual search radius (2D px, 3D m)
```

## ItemList
An `ArrayList<PlayerItem>` that is safe for game logic:
```java
ItemList selected = new ItemList();
selected.addOnce(unit);
selected.alive();                     // drops destroyed elements, returns the list
selected.each(new ItemList.Each() { public void run(PlayerItem u) { /* may add / remove / destroy here */ } });
PlayerItem n = selected.nearestTo(player);
```

## Fixed step
Rules that must run the same on every phone (economy ticks, AI decisions, a simulation):
```java
FixedStep.add(StageImp.of(player), 20, new Runnable() { public void run() { /* 20 times a second */ } });
FixedStep.alpha()        // 0..1 between two steps, to smooth drawing
FixedStep.stepNumber()   // 1, 2, 3...
```
A slow frame runs up to `FixedStep.maxStepsPerFrame` (5) steps, the rest is dropped. Steps run after physics and path finding, before `OnStep`. Stops while the scene is paused.

## Moving a group (Crowd)
`com.star4droid.template.nav.Crowd`: the whole list shares one search to the target, the elements keep apart and settle around the point instead of piling on it. Needs a Path grid (`navigation`). For top-down 2D scenes and 3D scenes; speeds and distances like the Navigation blocks (px, px / s in 2D; m, m / s in 3D).
```java
Crowd.move(selected, grid1, x, y, 160);     // an ItemList / List of elements, the Path grid element, target, speed
Crowd.move(unit, grid1, x, y, 160);         // one element joins the crowd
Crowd.setRadius(tank, 40);                  // room it keeps (default: half its size in 2D, 0.5 m in 3D)
Crowd.isMoving(unit)    Crowd.stop(unit)    Crowd.remove(unit)   // remove = others no longer avoid it
```
Elements cut off from the target do not move. When walls or obstacles change, the shared map is computed again by itself. An element moved by `Crowd` is taken away from `Nav.goTo / chase` (and the other way round: call `Crowd.remove` before giving it back to Navigation). One map of a 200 x 200 grid takes about 10 ms on a PC: give orders on taps, not every frame.

## States (StateMachine)
One active state with code for start / every update / end, states inside a parent state, rules that switch by themselves:
```java
final StateMachine brain = new StateMachine();
brain.add("work", null)                                   // a parent state without code
     .add("seek", "work", new StateMachine.State() { public void enter() { /* pick a field */ } })
     .add("mine", "work", new StateMachine.State() { public void update(float dt) { cargo += 50 * dt; if (cargo >= 700) brain.go("home"); } })
     .add("home", new StateMachine.State() { public void exit() { cargo = 0; } })
     .add("flee", null);
brain.rule("seek", "mine", new StateMachine.Condition() { public boolean test() { return atField; } });
brain.after("home", 2f, "seek");                           // leave "home" after 2 seconds
brain.anyRule("flee", 10, new StateMachine.Condition() { public boolean test() { return hp < 20; } });  // from every state, priority 10
brain.go("seek");                                          // start
// every frame (OnStep) or in a fixed step:
brain.update(dt);
brain.current()   brain.is("work")   brain.time()          // name, "is it this state or inside it", seconds in the state
```
`enter` runs parent first, `exit` child first; moving between two children keeps the parent running. `go` called from inside state code takes effect when that code returns. Keep one machine per element in a body script field.

The **States** behavior (States 3D) covers the common case without code: parameters `states` ("idle,patrol,chase"), `startState`, and `transitions` = automatic changes `from>to:after 2` (seconds in the state) or `from>to:on NAME` (a signal), separated by `;`, `*` as from = any state. Example: `idle>patrol:after 2;patrol>chase:on seen;chase>patrol:on lost;*>dead:on died`. Send a signal with the block *send signal to states* (`signal("seen")`); put each state's logic in the events onStateStart / onStateUpdate / onStateEnd. In the editor the user draws this in the behavior's **States diagram** button.

## Data tables (Tables)
Files `data/NAME.csv` in the project: first line = column names, first column = the name of each row. Lines starting with `#` are notes; text with commas goes in "quotes". A row with a column `inherits` takes its empty cells from the row named there.
```
id,hp,speed,cost,inherits
tank,560,6.6,800,
heavyTank,1500,,2200,tank
```
```java
float hp = Tables.number("units", "heavyTank", "hp");      // 1500
float sp = Tables.number("units", "heavyTank", "speed");   // 6.6, inherited from tank
String s = Tables.text("units", "tank", "cost");           // "800" ("" when missing)
for (String row : Tables.rows("units")) { /* every row name, in file order */ }
Tables.rowCount("units")   Tables.rowAt("units", 0)   Tables.hasRow("units", "tank")
```
Blocks (Game tools): *table ___ row ___ number of ___*, *... text of ___*, *rows in table ___*, *name of row ___ in table ___*. The file is read again when it changes. Make the file with the `files` tool (`data/units.csv`).
In the editor the user edits these files as a grid (Files, a .csv file, or Create, Data table).

## Effects that repeat (Pool3D)
3D only: shows a hidden copy of an element at a point for some seconds and uses it again later (explosions, sparks, markers):
```java
Pool3D.show(boomFx, x, y, z, 1.5f);   // boomFx: a 3D element (particles...) kept hidden in the scene
```
Block (Game tools, 3D scenes): *Show effect copy at point*. For elements without game state of their own.

## Kinds of ground (NavAreas)
Every cell of a Path grid has an area number 0..15 (0 = ordinary ground; the rest mean what you decide: 1 water, 2 road...). A group walker limited to some areas only uses those, so one grid serves land, sea and amphibious units. Walls stay walls for all.
```java
NavAreas.setRect(grid1, x1, y1, x2, y2, 1);            // these cells are water
NavAreas.markBelowHeight(grid1, terrain1, 0.2f, 1);     // 3D: every cell whose terrain is lower than 0.2 m
Crowd.setAreas(boat, "1");   Crowd.setAreas(hover, "0,1");   Crowd.setAreas(tank, "0");   // "" = everywhere
```
Behavior parameter: Group Walker → *areas*. Blocks (Game tools): *Set ground area of cells*, *Set area of cells below height* (3D). A walker sent to ground it cannot use goes to the nearest cell it can.
Painted areas are stored in the grid's `Areas` property (set by the painter; text made by `NavAreas.encode`), so they load with the scene with no block.

## Lines, trails and ground marks (Draw3D, 3D scenes)
All drawn in one or two draw calls per frame. `seconds`: how long it stays (fades out at the end); 0 = this frame only. Colors `#RRGGBBAA`.
```java
Draw3D.line(x1, y1, z1, x2, y2, z2, 0.2f, "#FFD54F", 0.3f, true);   // true = glowing beam
Draw3D.ring(x, y, z, 3, 0.25f, "#6FFF9A", 1);       // flat ring on the ground (range, order marker)
Draw3D.disc(x, y, z, 3, "#000000AA", 5);            // soft mark fading to its edge (scorch, glow)
Draw3D.rect(x, y, z, 8, 6, 0, "#6FFF9A55", 0);      // flat rectangle (placement ghost), yaw in degrees
int id = Draw3D.ringOn(unit, 1.2f, 0.15f, "#6FFF9A");   // follows the element (selected unit)
Draw3D.discOn(unit, 1, "#00000088");                // cheap round shadow under it
Draw3D.trailOn(rocket, 0.3f, "#FFFFFFAA", 0.6f, false);  // ribbon behind a moving element
Draw3D.remove(id);   Draw3D.clearOn(unit);   Draw3D.clearAll();
```
Blocks (Game tools, 3D): *Draw line / beam*, *Draw ring on the ground*, *Draw soft mark on the ground*, *Show ring under element*, *Show round shadow under element*, *Show trail behind element*, *Remove marks of element*.

## A picture painted at run time (Canvas3D, 3D scenes): fog of war
```java
Canvas3D fog = Canvas3D.get("fog", 128, 128).map(-50, -50, 50, 50).fill("#000000DD");  // covers the ground from (-50,-50) to (50,50)
fog.showOn(fogPlane);                               // a PLANE element a little above the map
// a few times per second: darken again, then open holes around your units
fog.fill("#000000DD");
fog.softCircle(unit.position.x, unit.position.z, 12, "#00000000");
float covered = fog.alphaAt(enemyX, enemyZ);       // 0 clear .. 1 covered: hide enemies when > 0.5
```
Also `circle`, `rect`. Blocks (Game tools, 3D): *Make paint canvas*, *Show canvas on element*, *Fill canvas*, *Paint soft circle on canvas*, value *canvas ___ cover at ___ ___*. If the picture looks mirrored on the element, swap the two corners in `map`.

## Many copies of one model (Batch3D, 3D scenes)
Hundreds of the same unit, tree or bullet in very few draw calls: the copies are merged into one mesh every frame (works on every phone). They take the scene's sun, ambient light and fog, and a tint each. A model animated by bones works too: every copy of one batch shows the pose its template element has in that frame, with its normal smooth blending, so keep one template per look (one walking, one idle) and move an element between batches by changing its tag. Limits: copies stand upright (heading only), no shadows cast (use *Shadow under element*), one texture per model; the bones are computed on the processor, so keep a boned batch to a few hundred thousand corners in total.
```java
Batch3D tanks = Batch3D.of(tankModel);      // tankModel: a 3D element whose model is copied
tanks.follow("tank");                       // draw every element tagged "tank" as a copy, each frame
tanks.setTint(tank7, "#FF4A3D");            // team color of one of them
// or copies that are not elements at all (scenery):
Batch3D.of(tree).clear().add(x, y, z, yaw, 1f, "#FFFFFF");
```
With `follow`, the tagged elements stay as they are (visible, with their scripts, behaviors, physics and touch): the scene stops drawing them itself while the batch draws them. A hidden element is not drawn by the batch either. Blocks (Game tools, 3D): *Draw all with tag as one batch*, *Set batch tint of element*.

## Lists made from one row (UIList)
One row designed once in a UI holder, repeated for every item: a shop, a build menu, a high-score table, save slots.
```java
// "row" = id of the row node inside the holder; its inner nodes keep their ids with _1, _2 ... added
UIList.fill(shopUi, "row", 6);
UIList.item(shopUi, "row", 2, "title").setText("Sword");   // node "title" of the 3rd row (rows count from 0)
UIList.fillFromTable(shopUi, "row", "items");               // one row per line of data/items.csv: a node whose id is a column name gets that cell
UIList.onClick(shopUi, "row", (index) -> buy(index));
```
Blocks (Game tools): *Fill UI list*, *Fill UI list from table*, *UI id of row ___ node ___*. Put the row inside a scroll node for long lists.

## Shaders: shared values, team color, fog of war, mirror
- A value every shader can read: declare `uniform float u_NAME;` in the shader code and set it once with the block *Set shared shader value* (`UserShader.setGlobal("NAME", 1f)`, `setGlobalColor("NAME", "#FF0000")`).
- `builtin:teamcolor`: paints the color `u_team` where the picture is marked (alpha below 1, or pure magenta on opaque pictures). One texture for every team.
- `builtin:fogofwar`: darkens the element where a paint canvas covers the ground; show the canvas with *Show canvas to shaders* (`Canvas3D.get("fog").showToShaders()`). In your own code: `worldTex(worldPos)` reads that picture by place.
- Mirror floor: give a level element (PLANE, floor, calm water) the Shader `builtin:mirror`; it reflects the scene by itself, in the editor and the game (no block). Shader Params (wet street): `reflect=0.75;blur=0.15;streak=0.5;ripple=0;wet=0.5` - reflect strength, blur, streak (long lights like wet asphalt), ripple (moving water / rain), wet (darker ground), all 0..1. One mirror per scene (the first such element), about half a frame more; its picture size follows the graphics quality; nothing should lie under it. Block *Make element the scene mirror* (`B3.setMirror(floor)`) picks one from code (gives the shader when the element has none); *Turn scene mirror off*. In your own shader: `reflection()` returns the mirrored color at this pixel.
- Bloom (glow around neon, lamps, lit windows): scene settings `Bloom` (0 off, 1 normal, up to 3), `Bloom Threshold` (0..1, lower = more glows, 0.7), `Bloom Radius` (0.5..3); or block *Set glow (bloom)* (`B3.setBloom(1, 0.7, 1)`); or Post Params `bloom=1;bloom_threshold=0.6;bloom_radius=1.5`. Works with any Post Effect, shown in the editor too; off when the player's graphics turn screen effects off (LOW). Night neon street: dark sky / NIGHT preset, emissive signs, mirror street with streak, Bloom 1.2, threshold 0.6, filmic 0.5.
- Realistic look (Render Mode PBR, a real `Sky Image`): `Sky Lighting` true (lit by the sky picture), `Sun From Sky` true (shadows match the picture), `HDR` true + `Exposure`, shadows on the floor (a `builtin:mirror` floor receives them), `Contact Shadows` under cars; car paint = `Clearcoat` 1 + `Clearcoat Roughness` 0.03, windows = `Transmission` 1; a model's own paints: `Paint Variant` / block *Set paint variant*. Camera: `Lens Flare`, `Light Shafts`, `Depth Of Field`, `Motion Blur`, `Height Fog` (play only). Indoors: a PROBE element in each room (reflections of the room, not the sky) and Scene settings > Bake lighting (dark corners on Static Object scenery). Details: read_docs scenes "Realistic surfaces".
- Picture look: block *Set picture look* (`B3.setLook(contrast, saturation, warmth, filmic)`) or scene setting Post Params `contrast=1.1;saturation=1.15;warmth=0.1;filmic=0.5`. Works with or without a Post Effect; skipped when the player's graphics setting turns screen effects off.

## Many tool calls in one (steps)
`steps {steps:[{tool,args},...], stop_on_error:true}` runs up to 40 calls on the phone in order and answers once: create elements, add behaviors, write events and run the game in a single round trip. Not allowed inside: steps, wait_for_app, set_plan, finish_work.

## Costs
Rebuilding the index for 3000 tagged elements and asking 500 "nearest" questions takes a few ms on a PC, several times more on a phone: tag only what you search for, ask per unit every 0.3 s (not every frame).
