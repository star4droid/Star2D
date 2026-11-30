# General kit: tags, searches, lists, signals, states, fixed step, commands, gestures

Building blocks for bigger games (strategy, tower defense, crowds, card and management games...). Nothing here knows what a game is about: a tag is any word, a signal any name. Works in 2D and 3D scenes; places are px in 2D and meters on the ground (x, z) in 3D, like the Navigation blocks. From Java: `com.star4droid.template.kit.Kit`.

## 1. Tags (category "Tags & Search")
Every element has the property `Tags`: words separated by commas (`"enemy,flying"`). Set it with `elements set`. At run time: `addTag`, `removeTag`, C-block `ifHasTag`, values `___ has tag ___`, `tags of ___`, `count of tag ___`.

## 2. Searches by place
Fast even with hundreds of elements (a grid index rebuilt once per frame; only tagged elements are in it).
- `nearest ___ to ___ within ___` (tag, element, distance; 0 = any distance; never the element itself), `nearest ___ to point ___ ___ within ___`. Nothing found = no element: check with `ifThen` `___ != null` before using it.
- Lists: `elements with tag ___`, `elements ___ in circle ___ ___ radius ___` (closest first), `elements ___ in box ___ ___ to ___ ___` (two opposite corners), `elements ___ on line ___ ___ to ___ ___ width ___`, value `count of ___ in circle ...`.
- Loop `forEachTag` (fields `tag`, `var`): the blocks inside run once per element; `var` is the element of the turn.
- `keepApart` (tag, distance, strength 0..1): call it every step so a crowd does not pile up on one point. Elements with a DYNAMIC body are pushed by velocity (walls still stop them), others are moved.

## 3. Lists and maps (category "Lists & Maps")
- A list for one event: `listNew` (field `var` = its name). A list the scene keeps: a scene variable of type `KList` (Variables panel). Same for maps: `mapNew` / type `KMap`.
- Lists hold numbers, texts or elements. Positions start at 1. `listAdd`, `listInsert`, `listSet`, `listRemove`, `listRemoveAt`, `listClear`, `listSort`, `listSortByDistance`, `listShuffle`; values `size of list ___`, `number / text / element ___ of list ___`, `list ___ has ___`, `position of ___ in list ___`.
- Loop `forEachIn` (fields `list`, `var`): `var` is the value of the turn; use the value blocks `element ___`, `number ___`, `text ___` to read it. The loop goes through a copy, so the list may change inside.
- Maps keep a value under a name: `mapPut`, `mapAdd` (changes a number, a missing name starts at 0), `mapRemove`, `mapClear`; values `number / text / element ___ of map ___`, `map ___ has ___`, `size of map ___`, `names of map ___` (a list).

## 4. Signals and states (category "Signals & States")
- `sendSignal` (name, data) and `sendSignalTo` (element, name, data) run the scene event `onSignal(name, data, from, to)`. Elements talk without knowing each other: compare `name` (and `to`) in the event.
- `setState` (element, state name) + C-block `ifState`, values `state of ___`, `seconds ___ is in its state`. The scene event `onStateChanged(current, state, previous)` runs only when the state really changes. Use it for AI ("idle" -> "chase" -> "attack") and for game phases.

## 5. Fixed step and seeded random (category "Steps & Commands")
- `setStepRate 30` in `OnCreate`: the scene event `onFixedStep(step)` then runs exactly 30 times per second on every phone, fast or slow. Put game rules there instead of `OnStep` when they must not depend on the frame rate.
- `setSeed`, values `seeded random ___ to ___`, `seeded random whole ___ to ___`, C-block `ifChance`: the same seed gives the same numbers again (levels made from a seed, replays, network play).

## 6. Commands: the same on every phone
For games with many elements on the local network, send what the players DO instead of where every element is:
1. Every phone: `setStepRate 30` in `OnCreate`, a NETWORK element as usual (see `network`).
2. A player acts: `sendCommand "move" "<data>"` (any phone).
3. Every phone gets the scene event `onCommand(name, data, player, step)` in the same step and the same order; change the game there and in `onFixedStep` only, using only seeded random numbers.
The host numbers the steps; the other phones never step past it, and a phone that opens the scene late gets everything said so far. Alone (no network) the same blocks work, so one game plays both ways. `setCommandDelay` (default 3 steps). `checkSame <number>` + scene event `onOutOfStep(player, step)` tell when a phone no longer has the same game.
Limits: positions moved by the Box2D / Bullet physics are not guaranteed to be equal on different phones; move the elements of such a game by blocks (Navigation, `moveBy`, tweens) and keep physics for effects. There is no automatic repair of a phone that is out of step yet.

## 7. Touch gestures (scene events)
`onTap(x, y, count)` (count 2 = double tap), `onLongPress(x, y)`, `onDragStart(x, y)`, `onDrag(x, y, dx, dy)`, `onDragEnd(x, y)`, `onPinch(scale, x, y)`. A gesture that starts on a UI element is left to that element. x / y are world px in 2D scenes (use them directly with the search blocks) and screen px (y up) in 3D scenes. Values `gesture screen x / y`, `fingers on screen`.

## Recipes
- Select with a box: `onDragStart` stores x, y in variables; `onDragEnd`: `forEachIn` `elements "unit" in box startX startY to x y`.
- Tower shoots the closest: `onFixedStep`: `forEachTag "tower" t` -> target = `nearest "enemy" to t within 300`.
- Camera by fingers: `onDrag` moves the camera by -dx, -dy; `onPinch` sets the zoom.
