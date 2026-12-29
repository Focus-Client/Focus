yo shitzu whyd you vibe the docs

i alr had some perfectly fine b


# Focus scripting

Focus can load AngelScript modules from the `Focus/scripts` folder (in the game's working folder).
Every `.as` file in that folder is loaded on start. Use `.scripts reload` in chat to reload all
scripts after you edit them.

Scripts are compiled by the AngelScript 2.39 engine with the string, array and math add-ons enabled.
A script error disables that script module and logs the reason to chat (or to the console if you
are not in a world).

## Your first script

Each module is a class that extends `Module`. The base class gives you three methods to override:
`onEnable()`, `onDisable()` and any event handler listed under [Events](#events).

```angelscript
class SprintReset : Module {
    int messageHandle;

    SprintReset() {
        super("Sprint Reset", "Resets sprint every tick", "Movement");
        messageHandle = settings::addBool("Notify", true);
    }

    void onTick() {
        if (!player::inWorld()) return;
        player::setSprinting(false);
    }

    void onDisable() {
        if (settings::getBool(messageHandle)) chat::notify("Sprint Reset", "Off");
    }
}
```

Rules:

- The constructor must call `super(name, description, category)`.
- `category` is `Combat`, `Player`, `Movement`, `Visual`, `Exploits` or `Ghost` (any case).
- One file can hold more than one module class. Each class becomes its own module.
- Settings can only be created inside the constructor.

## Settings

Settings show up in the Click GUI on the script module.

| Function | Returns |
| --- | --- |
| `int settings::addBool(const string &in label, bool value)` | handle |
| `int settings::addNumber(const string &in label, double value, double min, double max, double step)` | handle |
| `int settings::addMode(const string &in label, const string &in modes, const string &in default)` | handle |
| `bool settings::getBool(int handle)` | current value |
| `double settings::getNumber(int handle)` | current value |
| `string settings::getMode(int handle)` | current option |

`modes` is a comma separated list, for example `settings::addMode("Mode", "Normal,Reverse,Smart", "Normal")`.

## Events

Put a handler method on your module class. The handler takes no arguments. Read and change data
with the `event::` functions inside the handler.

```angelscript
void onPreMotion() {
    event::setYaw(90.0f);
    event::cancel();
}
```

Every handler below is optional. "cancel" means `event::cancel()` works in that handler.

| Handler | Event | event:: data | Cancel |
| --- | --- | --- | --- |
| `onTick()` | `TickEvent` | none | no |
| `onPreUpdate()` | `PreUpdateEvent` | none | yes |
| `onPreMotion()` | `PreMotionEvent` | x, y, z, yaw, pitch, onGround, sprinting (get/set) | yes |
| `onPostMotion()` | `PostMotionEvent` | none | no |
| `onMove()` | `MoveEvent` | forward, strafe, jump, sneak, sneakSlowDown (get/set) | no |
| `onStrafe()` | `StrafeEvent` | forward, strafe, friction, yaw (get/set), setSpeed (3 overloads) | yes |
| `onJump()` | `JumpEvent` | jumpMotion, yaw (get/set) | yes |
| `onLook()` | `OnLookEvent` | none | no |
| `onItemSlowdown()` | `ItemSlowdownEvent` | slowForward, slowStrafe (get/set) | yes |
| `onHitSlowDown()` | `HitSlowDownEvent` | hitSlowDown, hitSprint (get/set) | yes |
| `onBlockCollision()` | `BlockCollisionEvent` | none | yes |
| `onClientPacket()` | `ClientPacketEvent` | packet (class name), delay (ms) | yes |
| `onServerPacket()` | `ServerPacketEvent` | packet (class name), delay (ms) | yes |
| `onAttack()` | `AttackEvent` | target (Entity or null) | yes |
| `onLeftClick()` | `LeftClickEvent` | none | yes |
| `onRightClick()` | `RightClickEvent` | none | yes |
| `onMiddleClick()` | `MiddleClickEvent` | none | yes |
| `onMouseOver()` | `MouseOverEvent` | range, expand (get/set), target (Entity or null) | no |
| `onSendChat()` | `SendChatEvent` | message (get/set) | yes |
| `onKeyPress()` | `KeyPressEvent` | key | no |
| `onKill()` | `PlayerKillEvent` | entity (Entity) | no |
| `onDamage()` | `PlayerDamageEvent` | none | no |
| `onDeath()` | `PlayerDeathEvent` | none | no |
| `onEntityUpdate()` | `EntityUpdateEvent` | entity (Entity) | no |
| `onWorldJoin()` | `WorldJoinEvent` | none | no |
| `onRender2D()` | `Render2DEvent` | partialTicks | no |
| `onRender3D()` | `Render3DEvent` | none | no |
| `onRenderSky()` | `RenderSkyEvent` | partialTicks | yes |

### event:: reference

- Cancel: `void cancel()`, `void setCancelled(bool)`, `bool cancelled()`
- Packets: `string packet()`, `void delay(int ms)` (cancels the packet and sends it again later)
- Position and look: `double x()`, `setX(double)`, `y()`, `setY(double)`, `z()`, `setZ(double)`,
  `float yaw()`, `setYaw(float)`, `float pitch()`, `setPitch(float)`
- Ground and sprint: `bool onGround()`, `setOnGround(bool)`, `bool sprinting()`, `setSprinting(bool)`
- Movement: `float forward()`, `setForward(float)`, `float strafe()`, `setStrafe(float)`,
  `bool jump()`, `setJump(bool)`, `bool sneak()`, `setSneak(bool)`,
  `double sneakSlowDown()`, `setSneakSlowDown(double)`,
  `float friction()`, `setFriction(float)`, `void setSpeed(double)`,
  `float jumpMotion()`, `setJumpMotion(float)`
- Item slowdown: `float slowForward()`, `setSlowForward(float)`, `float slowStrafe()`, `setSlowStrafe(float)`
- Hit slowdown: `double hitSlowDown()`, `setHitSlowDown(double)`, `bool hitSprint()`, `setHitSprint(bool)`
- Chat and keys: `string message()`, `setMessage(const string &in)`, `int key()`
- Entities: `Entity@ target()` (onAttack, onMouseOver), `Entity@ entity()` (onKill, onEntityUpdate)
- Render: `float partialTicks()`
- Mouse over: `double range()`, `setRange(double)`, `float expand()`, `setExpand(float)`

Asking an event for a field it does not have is a script error. For example, `event::jump()` only
works inside `onMove()`.

## Types

### Entity

`Entity@` is a handle to a loaded Minecraft entity. It is `null` when there is no entity, so always
check `if (entity !is null)` or `entity.valid()`. An Entity handle is only valid in the current
world; do not keep it after a world change. Use `world::entities()`, `world::players()`,
`player::nearestTarget()` or `event::target()` to get one.

| Method | Returns |
| --- | --- |
| `bool valid()` | the entity is still loaded in this world |
| `bool self()` | this is you |
| `bool player()` | this is a player |
| `bool living()` | this is a living entity |
| `bool dead()` | the entity is null or dead |
| `int id()` | entity id, or -1 |
| `string name()` | entity name |
| `string type()` | entity class name, for example `EntityPlayer` |
| `double x()`, `y()`, `z()` | position |
| `float yaw()`, `pitch()` | rotation |
| `double motionX()`, `motionY()`, `motionZ()` | motion |
| `double width()`, `height()`, `eyeHeight()` | size |
| `float health()`, `maxHealth()` | the tracked health that the Target HUD and ESP use |
| `int hurtTime()` | hurt time, 0 when not hurt |
| `bool invisible()`, `sneaking()`, `sprinting()`, `onGround()` | state |
| `double distance()` | distance from you, or -1 |
| `double distanceTo(Entity@ other)` | distance to another entity, or -1 |

### Timer

A `Timer` starts counting from the moment it is created. Declare it in a module class and call it
on every tick; it does not tick on its own.

```angelscript
class BlinkTimer : Module {
    Timer timer;

    BlinkTimer() {
        super("Blink Timer", "Example timer use", "Misc");
    }

    void onTick() {
        if (timer.hasElapsed(1000.0)) {
            chat::print("one second passed");
            timer.reset();
        }
    }
}
```

| Method | Returns |
| --- | --- |
| `bool hasElapsed(double ms)` | true when `ms` milliseconds passed |
| `bool hasElapsed(double ms, bool reset)` | same, and resets the timer when it returns true |
| `int64 time()` | milliseconds since the last reset |
| `int64 timeExact()` | same, with sub-millisecond precision where available |
| `void reset()` | start counting again from now |
| `void setTime(int64 time)` | set the timer start time |
| `bool stopAfter(int64 ms)` | true when `ms` milliseconds passed |
| `bool stopAfter(int64 ms, bool reset)` | same, and resets the timer when it returns true |

## API reference

All namespaces below are available in every script. Functions listed with the same name and
different arguments are overloads; pick the one that matches your arguments.

### client::

- `string name()`, `string version()`, `string build()`
- `int64 time()` - milliseconds since the Unix epoch
- `int fps()`
- `string date()`
- `void timer(float speed)`, `void resetTimer()`, `float timerSpeed()` - game timer speed

### chat::

- `void log(const string &in message)` - console log
- `void print(const string &in message)` - chat, or console when not in a world
- `void send(const string &in message)` - sends a chat message
- `void notify(const string &in message)`
- `void notify(const string &in title, const string &in message)`
- `void notify(const string &in message, int ms)`

### player::

- `bool inWorld()`, `string name()`, `float health()`
- `double x()`, `y()`, `z()`, `float yaw()`, `pitch()`
- `bool onGround()`, `bool isSprinting()`, `setSprinting(bool)`, `bool isSneaking()`
- `double motionX()`, `motionY()`, `motionZ()`, `void setMotionX/Y/Z(double)`
- `void setPosition(double x, double y, double z)`
- `void setYaw(float)`, `void setPitch(float)` - client side rotation
- `int hurtTime()`, `float fallDistance()`, `int ticksExisted()`
- `bool isUsingItem()`, `int heldSlot()`, `void setHeldSlot(int)`
- `bool inLiquid()`, `bool onLiquid()`, `bool isBlockUnder(double height)`, `bool isDiagonal()`
- `bool canSee(Entity@ entity)` - true when no block is between your eyes and the entity
- `bool inTeam(Entity@ entity)` - same team colour in the display name
- `Entity@ nearestTarget(double range)` - closest player target, or null
- `array<Entity@>@ nearestTargets(double range)` - all targets in range
- `bool isGoodPotion(int id)`
- `void holdAttack(bool held)` - presses or releases the attack key

### move::

- `void stop()`, `bool moving()`, `bool onGround()`
- `double speed()`, `void setSpeed(double speed)`, `double baseSpeed()`
- `void strafe()`, `void strafe(double speed)`, `double direction()`
- `bool canJump()`, `bool isStraight()`, `bool canOmniSprint()`, `bool enoughForSprint()`
- `double predictedMotion(double motion, int ticks)`
- `double speedPotionAmp(double amplifier)`
- `double findGround()`, `bool movingMotion()`, `double speedPosBased()`

### rotation::

- `void set(float yaw, float pitch, double speed)` - step rotation toward the target
- `void set(float yaw, float pitch, double speed, const string &in moveFix)` - `moveFix` is `off`, `silent` or `strict`
- `void setVisual(float yaw, float pitch)` - visual rotation only
- `float yawTo(Entity@ entity)`, `float pitchTo(Entity@ entity)` - rotation toward the closest point of the entity box
- `float yawTo(double x, double y, double z)`, `float pitchTo(double x, double y, double z)` - rotation toward a point
- `void smooth(float yaw, float pitch, double speed)` - smooth step toward the target, result in `resultYaw()` / `resultPitch()`
- `void move(float yaw, float pitch, double speed)` - one movement step toward the target, result in `resultYaw()` / `resultPitch()`
- `void fixSensitivity(float yaw, float pitch)` - sensitivity patch from your previous rotation, result in `resultYaw()` / `resultPitch()`
- `void fixSensitivity(float yaw, float pitch, float previousYaw, float previousPitch)` - sensitivity patch from a given rotation
- `float resultYaw()`, `float resultPitch()` - result of the last `smooth`, `move` or `fixSensitivity` call
- `float movementYaw()`, `bool canSprint()`

### world::

- `string block(double x, double y, double z)` - block name, for example `minecraft:stone`
- `string blockRelative(double dx, double dy, double dz)` - block at your position plus an offset
- `bool replaceable(int x, int y, int z)`, `bool interactable(int x, int y, int z)`
- `bool validBlock(double x, double y, double z)` - normal full block, good for placing
- `array<Entity@>@ entities()` - every loaded entity
- `array<Entity@>@ players()` - every loaded player
- `Entity@ entityInSight(float yaw, float pitch, double range, float expand)` - entity your look ray hits, or null
- `bool overBlock(int x, int y, int z)` - your look ray hits this block
- `bool overBlock(float yaw, float pitch, int x, int y, int z)` - same, with a given rotation
- `bool hitsFace(float yaw, float pitch, int x, int y, int z, const string &in facing)` - ray hits that block face, `facing` is `up`, `down`, `north`, `south`, `west` or `east`

### inventory::

- `int blockSlot()` - hotbar slot with a placeable block, or -1
- `int blockCount()`
- `int itemSlot(const string &in item)` - hotbar slot with that item id, example `minecraft:diamond_sword`
- `bool holdingSword()`
- `void swap(int slot, bool server)`, `void swap(int slot, bool server, bool swapBack)`
- `void swapBack()`, `bool swapped()`

### packets::

- `void blink()`, `void blink(bool cancelReceived)`, `void stopBlink()`, `bool blinking()`
- `bool bad()`, `bool bad(bool slot, bool attack, bool swing, bool block, bool inventory)` - true when a bad-packet check blocks the action right now
- `bool badSlot()`, `badAttack()`, `badSwing()`, `badBlock()`, `badInventory()`
- `void mine()` - sends block break packets for the block you look at
- `void resetMine()`

### math::

- `double random(double min, double max)`, `int randomInt(int min, int max)`
- `double round(double value, int places)`, `double clamp(double value, double min, double max)`
- `float wrapDegrees(float)`, `float angleDiff(float a, float b)`, `double wrappedDiff(double a, double b)`
- `double interpolate(double a, double b)`
- The AngelScript math add-on is also registered: `sin`, `cos`, `tan`, `sqrt`, `pow`, and so on.

### render::

All 2D coordinates are in scaled screen pixels (see `screenWidth()` / `screenHeight()`).

- `void rect(double x, double y, double width, double height, int argb)`
- `void gradient(double left, double top, double right, double bottom, bool sideways, int start, int end)`
- `void centerGradient(double left, double top, double right, double bottom, int edge, int center)`
- `void borderedRect(float left, float top, float right, float bottom, float width, int fill, int border)`
- `void text(const string &in text, float x, float y, int argb)` - Minecraft font
- `int textWidth(const string &in text)`, `int textHeight()`
- `void fontText(const string &in text, const string &in font, int size, float x, float y, int argb)` - custom font, for example `font` `"focus"` with size `18`
- `float fontTextWidth(const string &in text, const string &in font, int size)`
- `void image(const string &in location, float x, float y, float width, float height)` - resource location
- `void progressBar(float progress, float alpha, float centerX, float centerY, float width, float thickness)`
- `void rotated2D(float x, float y, float width, float height, double angle)` - rotated rectangle
- `float interpolate(float from, float to, float partialTicks)`, `float interpolateAngle(float from, float to, float partialTicks)`
- `float alpha()`, `void setAlpha(float)`, `void resetAlpha()`
- `float scale()`, `void scissor(float x, float y, float width, float height)`, `void endScissor()`
- `int screenWidth()`, `int screenHeight()`
- `double camX()`, `camY()`, `camZ()` - camera position, use it for 3D drawing
- `void box(double x1, double y1, double z1, double x2, double y2, double z2)` - filled 3D box, render-relative coordinates
- `void outlinedBox(double x1, double y1, double z1, double x2, double y2, double z2)` - outlined 3D box, render-relative coordinates
- `void playerPosition(double x, double y, double z)` - player-shaped highlight at a world position
- `bool inView(Entity@ entity)`
- `float screenX(double x, double y, double z)`, `float screenY(double x, double y, double z)`, `float screenDepth(double x, double y, double z)` - 2D projection of a render-relative point, `NaN` when it fails

For 3D drawing subtract the camera position from world positions, for example
`render::box(x - render::camX(), y - render::camY(), z - render::camZ(), ...)`.

### gl::

- `void push()`, `void pop()`, `void translate(double x, double y, double z)`, `void scale(float x, float y, float z)`, `void rotate(float angle, float x, float y, float z)`
- `void color(int argb)`, `void resetColor()`
- `void enableDepth()`, `void disableDepth()`, `void startBlend()`, `void endBlend()`
- `void setup2D()`, `void end2D()`, `void start3D()`, `void stop3D()`
- `void startRotate(float x, float y, float angle)`, `void endRotate()`
- `void bindTexture(int texture)`
- `void disableTexture()`, `void enableTexture()`
- Immediate mode: `void begin(int mode)`, `void end()`, `void vertex(double x, double y, double z)`, `void vertex(double x, double y, double z, int argb)`, `void color4(int argb)`
- Mode constants: `points()`, `lines()`, `lineStrip()`, `lineLoop()`, `triangles()`, `triangleStrip()`, `triangleFan()`, `quads()`, `quadStrip()`

### color::

- `int main()`, `int theme()`, `int themeSecond()`, `int gradientStart()`, `int gradientEnd()`
- `int wave(int index)`, `int astolfo(int yOffset, int yTotal)`
- `int withAlpha(int argb, int alpha)`, `int opacity(int argb, float opacity)`
- `int mix(int from, int to, float amount)`, `int mixHue(int from, int to, float amount)`
- `int backAndForth(int speed, int index, int from, int to, bool trueColor)`

### keys::

- `bool down(int key)`
- `string name(int key)`, `int code(const string &in name)`
- `bool isMouse(int key)`, `bool isModifier(int key)`

### friends::

- `bool isFriend(const string &in name)`
- `void add(const string &in name)`, `void remove(const string &in name)`
- `array<string>@ list()`

### clipboard::

- `void copy(const string &in text)`, `string paste()`

### modules::

- `bool enabled(const string &in module)`, `void toggle(const string &in module)`, `void setEnabled(const string &in module, bool enabled)`

### sound::

- `void play(const string &in location)`, `void play(const string &in location, float pitch)`
- `void playAt(const string &in location, float volume, float pitch)`

### anim::

`anim::create` returns a handle. `get(handle, target)` animates the value toward `target` and returns
the current value. `toggle(handle, on)` is the same with 1 or 0. Easing names are `LINEAR`,
`QUAD_OUT`, `CUBIC_IN_OUT`, `SINE_IN_OUT`, `EXPO_OUT`, `BACK_OUT`, `ELASTIC_OUT`, `BOUNCE_OUT`,
`SMOOTH_STEP` and other names in `Easing` (any case).

- `int create(const string &in easing, int durationMs)`, `int create(const string &in easing, int durationMs, double startValue)`
- `float get(int handle, double target)`, `float toggle(int handle, bool on)`
- `void set(int handle, double value)`, `bool done(int handle)`

## Example: target ESP box

```angelscript
class TargetBox : Module {
    TargetBox() {
        super("Target Box", "Draws a box on the nearest target", "Visual");
    }

    void onRender3D() {
        Entity@ target = player::nearestTarget(20.0);

        if (target is null) return;

        double x = target.x() - render::camX();
        double y = target.y() - render::camY();
        double z = target.z() - render::camZ();
        double half = target.width() / 2.0;

        render::box(x - half, y, z - half, x + half, y + target.height(), z + half);
        render::outlinedBox(x - half, y, z - half, x + half, y + target.height(), z + half);
    }
}
```

## Notes and limits

- Scripts cannot read or build raw packets yet. `event::packet()` gives the packet class name and
  `event::delay(int ms)` holds a packet for later.
- There is no script HUD element API yet. Draw with `render::` from `onRender2D()` or `onRender3D()`.
- `Entity@` uses the entity id of the current world. Create it fresh in each handler instead of
  storing it in a field across ticks or worlds.
- Script code runs on the game thread. Keep handlers short.
