Will he perform when he has money right in front of him?

# scripting api checklist

every util + every event, and what it'd be in scripts. `[x]` = already in BigAssTable.
script names are suggestions, rename whatever. `<-` is the java it wraps.

## do these first (a lot of stuff below needs them)

- [x] **event types**: skipped on purpose, handlers take no arguments and use `event::` instead (see the events section)
- [x] **cancel()** on every cancellable event (`Cancellable.setCancelled(true)`), plus `bool cancelled()`
- [x] **Entity type**: `Entity@` handle with `valid()`, `name()`, `type()`, `x()`, `y()`, `z()`, `yaw()`, `pitch()`, `health()`, `maxHealth()`, `hurtTime()`, `player()`, `living()`, `self()`, `dead()`...
- [x] **BlockPos / Vec3**: no type, functions take x, y, z (or ints for block pos) as separate args
- [x] **rotations**: java uses `float[] {yaw, pitch}`, scripts can just take/return yaw and pitch separately or a `Rotation` type
- [x] **arrays**: `Addons.registerScriptArray` plus prelude helpers so entity and friend lists come back as `array<Entity@>@` / `array<string>@`

## client `client::`

- [x] `string name()` / `version()` / `build()` <- Focus.NAME / VERSION / BUILD
- [x] `int64 time()` <- System.currentTimeMillis
- [x] `int fps()` <- Minecraft.getDebugFPS
- [x] `string date()` <- Date.getDate
- [x] `void timer(float)` <- TimerManager.set
- [x] `void resetTimer()` <- TimerManager.reset
- [x] `float timerSpeed()` <- TimerManager.getSpeed

## chat `chat::`

- [x] `void log(msg)` <- Focus.Logger.systemLog
- [x] `void send(msg)` <- player.sendChatMessage
- [x] `void notify(msg)` <- NotificationComponent.pop(message)
- [x] `void notify(title, msg)` <- NotificationComponent.pop(callReason, message)
- [x] `void notify(msg, int ms)` <- NotificationComponent.pop(message, delay)
- [x] `print` is still global in Scripts.start, move it here as `chat::print`?

## player `player::`

- [x] `inWorld()`, `name()`, `health()`, `x()`, `y()`, `z()`, `yaw()`, `pitch()`, `onGround()`
- [x] `motionX/Y/Z()` + `setMotionX/Y/Z(double)`
- [x] `setPosition(x, y, z)`
- [x] `setYaw(float)` / `setPitch(float)` (client side, for real rotations use rotation::)
- [x] `hurtTime()`, `fallDistance()`, `ticksExisted()`, `isSprinting()`, `setSprinting(bool)`, `isSneaking()`
- [x] `isUsingItem()`, `heldSlot()`, `setHeldSlot(int)`
- [x] `bool inLiquid()` <- PlayerUtils.inLiquid
- [x] `bool onLiquid()` <- PlayerUtils.onLiquid
- [x] `bool isBlockUnder(double height)` <- PlayerUtils.isBlockUnder
- [x] `bool isDiagonal()` <- PlayerUtils.isDiagonal
- [x] `bool canSee(Entity@)` <- PlayerUtils.canSeeEntity
- [x] `bool inTeam(Entity@)` <- PlayerUtils.inTeam(mc.thePlayer, entity)
- [x] `Entity@ nearestTarget(double range)` <- PlayerUtils.getNearestTarget
- [x] `array<Entity@>@ nearestTargets(double range)` <- PlayerUtils.getNearestTargetList
- [x] `bool isGoodPotion(int id)` <- PlayerUtils.isGoodPotion
- [ ] PlayerUtils.getPlacePossibility (3 overloads) / getEnumFacing (3 overloads): scaffold stuff, needs Vec3 + facing, later

## movement `move::`

- [x] `void stop()` <- MoveUtils.stop
- [x] `bool moving()` <- MoveUtils.isMoving
- [x] `bool onGround()` <- MoveUtils.isOnGround
- [x] `double speed()` <- MoveUtils.speed
- [x] `void setSpeed(double)` <- MoveUtils.setSpeed(speed, yaw, strafe, forward) with the player's current input
- [x] `void strafe()` / `void strafe(double)` <- MoveUtils.strafe
- [x] `double direction()` <- MoveUtils.direction
- [x] `double baseSpeed()` <- MoveUtils.getBaseMoveSpeed
- [x] `bool canJump()` <- MoveUtils.canJump
- [x] `bool isStraight()` <- MoveUtils.isStraight
- [x] `bool canOmniSprint()` <- MoveUtils.canOmniSprint
- [x] `bool enoughForSprint()` <- MoveUtils.enoughMovementForSprinting
- [x] `double predictedMotion(double, int ticks)` <- MoveUtils.predictedMotion
- [x] `double speedPotionAmp(int)` <- MoveUtils.speedPotionAmp
- [x] MoveUtils.findGround / findGroundB / isMovingMotion / getSpeedPosBased take a player, just pass mc.thePlayer
- [ ] MoveUtils.fixMovement(event, yaw): needs MoveEvent exposed first

## rotations `rotation::`

- [x] `void set(float yaw, float pitch, double speed)` <- RotationComponent.setRotations(rotations, speed, moveFix)
- [x] MoveFix mode for set() (enum -> int or string)
- [x] `void setVisual(float yaw, float pitch)` <- RotationComponent.setVisualRotations
- [x] `float yawTo(Entity@)` / `float pitchTo(Entity@)` <- RotationUtils.getRotationsToEntity
- [x] `float yawTo(x, y, z)` / `float pitchTo(x, y, z)` <- RotationUtils.getRotationsToVector
- [x] `smooth(yaw, pitch, speed)` + `resultYaw()`/`resultPitch()` <- RotationUtils.smooth (2 overloads)
- [x] `move(yaw, pitch, speed)` + `resultYaw()`/`resultPitch()` <- RotationUtils.move (2 overloads)
- [x] `fixSensitivity(yaw, pitch[, previousYaw, previousPitch])` + `resultYaw()`/`resultPitch()` <- RotationUtils.applySensitivityPatch (2 overloads)
- [x] `float movementYaw()` <- RotationUtils.getMovementYaw
- [x] `bool canSprint()` <- RotationUtils.canSprintWithRotations
- [ ] RotationUtils.getClosestPoint / getBoxPoint / getHitVec3 (2) / getVelocity / getPredictedEyes / getPredictedBox: need Vec3 + box
- [ ] RotationUtils.getHvhRotations / getReflectionRotations: killaura internals, maybe later
- [ ] RotationUtils.calculate(position, enumFacing) / resetRotation: later

## world `world::`

- [x] `string block(x, y, z)` (block name) <- BlockUtils.block(x, y, z)
- [x] `string blockRelative(dx, dy, dz)` <- BlockUtils.blockRelativeToPlayer
- [x] `bool replaceable(x, y, z)` <- BlockUtils.isReplaceable
- [x] `bool interactable(x, y, z)` <- BlockUtils.isInteractable
- [x] `bool validBlock(...)` <- BlockUtils.isBlockValid
- [ ] BlockUtils.findBlock / blockAt: check what they return first
- [x] `array<Entity@>@ entities()` <- mc.theWorld.loadedEntityList
- [x] `array<Entity@>@ players()` <- mc.theWorld.playerEntities
- [x] `Entity@ entityInSight(yaw, pitch, range, expand)` <- RayCastUtils.rayCast
- [ ] `rayCastBlock(...)` <- RayCastUtils.rayCastBlock
- [x] `bool overBlock(x, y, z)` / `overBlock(yaw, pitch, x, y, z)` <- RayCastUtils.overBlock (non-strict)
- [ ] `rayTraceFrom(...)` <- RayCastUtils.rayTraceFrom
- [x] `bool hitsFace(...)` <- RayCastUtils.hitsFace
- [ ] PlayerUtils.block / blockRelativeToPlayer are the same as BlockUtils, skip

## inventory `inventory::`

- [x] `int blockSlot()` <- InventoryUtils.getBlockSlot / ScaffoldUtils.getBlockSlot
- [x] `int itemSlot(string item)` <- InventoryUtils.getItemSlot
- [x] `bool holdingSword()` <- InventoryUtils.isHoldingSword
- [x] `int blockCount()` <- ScaffoldUtils.blockCount
- [x] `void swap(int slot, bool server)` <- SlotUtils.swap (2 overloads)
- [x] `void swapBack()` <- SlotUtils.swapBack
- [x] `bool swapped()` <- SlotUtils.isActive
- [ ] InventoryUtils.isWorthStealing(stack) / SlotUtils.getVisualStack: need an ItemStack type

## packets `packets::`

- [x] `void blink()` / `void blink(bool cancelReceived)` <- BlinkComponent.enable
- [x] `void stopBlink()` <- BlinkComponent.disable
- [x] `bool bad()` <- BadPacketsComponent.bad (+ the 5-flag overload)
- [x] `bool badSlot()` / `badAttack()` / `badSwing()` / `badBlock()` / `badInventory()` <- BadPacketsComponent.isSlot...
- [ ] PacketUtils.sendPacket / sendSilentPacket / receivePacket / receiveSilentPacket / queue: need packet building, do common ones by hand (C03 position, C0F transaction, C08 place...)
- [ ] `bool isClient(Packet@)` <- PacketUtils.isClientPacket

## math `math::`

- [x] `double random(min, max)` <- MathUtils.getRandom
- [x] `int randomInt(min, max)` <- MathUtils.getRandomInt
- [x] `double round(value, int places)` <- MathUtils.round
- [x] `double clamp(value, min, max)` <- MathUtils.clamp
- [x] `float wrapDegrees(float)` <- MathUtils.wrapDegrees
- [x] `float angleDiff(a, b)` <- MathUtils.getAngleDifference
- [x] `float wrappedDiff(a, b)` <- MathUtils.wrappedDifference
- [x] `interpolate(current, target)` <- MathUtils.interpolate
- [x] `Addons.registerScriptMath` gives sin/cos/sqrt/etc for free
- [ ] RenderUtils.clamp is the same as MathUtils.clamp, skip

## render `render::`

- [x] `rect(x, y, w, h, color)` <- Gui.drawRect2
- [x] `gradient(left, top, right, bottom, bool sideways, start, end)` <- RenderUtils.drawGradientRect
- [x] `centerGradient(left, top, right, bottom, edge, center)` <- RenderUtils.drawCenteredGradientRect
- [x] `borderedRect(...)` <- RenderUtils.drawBorderedRect
- [x] `text(string, x, y, color)` + `textWidth(string)` + `textHeight()` <- client font / mc.fontRendererObj
- [x] `image(path, x, y, w, h)` <- RenderUtils.drawImage
- [x] `box(...)` / `outlinedBox(...)` <- Render3DUtils.drawBoundingBox / drawOutlinedBoundingBox (render3d)
- [x] `playerPosition(x, y, z)` <- Render3DUtils.renderPlayerPosition
- [x] `rotated2D(x, y, w, h, angle)` <- Render2DUtils.customRotatedObject2D
- [x] `progressBar(progress, alpha, cx, cy, w, thickness)` <- ProgressBarUtils.draw
- [x] `bool inView(Entity@)` <- EspUtils.isInView
- [x] `float screenX/Y/depth(x, y, z)` <- EspUtils.projectOn2D (render-relative coords)
- [ ] EspUtils.getInterpolatedPos / getInterpolatedBoundingBox / getEntityPositionsOn2D: need Vec3 + box
- [x] `interpolate(old, now, partialTicks)` + Float/Angle/Int versions <- RenderUtils.interpolate*
- [x] `float alpha()` / `setAlpha(float)` / `resetAlpha()` <- RenderAlpha.get / set / reset
- [x] `scale()` / `scissor(x1, y1, x2, y2)` <- ScaleUtils.getScale / applyScissor
- [ ] RenderUtils.drawGif: needs a gif object, skip for now

## gl `gl::`

- [x] `push()` / `pop()` / `translate(x, y, z)` / `scale(x, y, z)` / `rotate(angle, x, y, z)` <- GlStateManager
- [x] `color(int)` / `resetColor()` <- RenderUtils.color / resetColor
- [x] `enableDepth()` / `disableDepth()` <- GlUtils
- [x] `startBlend()` / `endBlend()` <- GlUtils
- [x] `setup2D()` / `end2D()` <- GlUtils.setup2DRendering / end2DRendering
- [x] `start3D()` / `stop3D()` <- GlUtils
- [x] `startRotate(x, y, angle)` / `endRotate()` <- GlUtils
- [ ] GlUtils.enableCaps / disableCaps: takes GL constants, maybe expose a few as named functions instead
- [x] `bindTexture(int)` <- RenderUtils.bindTexture

## color `color::`

- [x] `int main()` <- ColorUtils.getMainColor
- [x] `int theme()` <- ColorUtils.getColor
- [x] `int themeSecond()` <- ColorUtils.getColors().getSecond()
- [x] `int gradientStart()` / `gradientEnd()` <- ColorUtils.getGradientStart / End
- [x] `int wave(int index)` <- ColorUtils.getWaveColor
- [x] `int astolfo(int yOffset, int yTotal)` <- ColorUtils.astolfoColors
- [x] `int withAlpha(int color, int alpha)` <- RenderUtils.withAlpha / withAlphaColor
- [x] `int opacity(int color, float)` <- RenderUtils.applyOpacity
- [x] `int mix(int a, int b, float amount)` <- RenderUtils.interpolateColor / interpolateColorC
- [x] `int mixHue(int a, int b, float amount)` <- RenderUtils.interpolateColorHue
- [x] `int backAndForth(speed, index, start, end, trueColor)` <- RenderUtils.interpolateColorsBackAndForth
- [ ] RenderUtils.astolfoColors is the same as ColorUtils, skip

## keys `keys::`

- [x] `bool down(int key)` <- Keyboard.isKeyDown
- [x] `string name(int key)` <- KeyUtils.getKeyName
- [x] `int code(string name)` <- KeyUtils.stringToKey / findKeycode
- [x] `bool isMouse(int key)` <- KeyUtils.isMouseKey
- [x] `bool isModifier(int key)` <- KeyUtils.isModifier
- [ ] KeyUtils.capitalize / findKeyString / mouseButtonToKeyCode / sameKey / getBindableKey: internal, skip unless needed

## friends `friends::`

- [x] `bool is(string name)` <- FriendUtils.isFriend
- [x] `void add(string)` / `remove(string)` <- FriendUtils.add / remove
- [x] `array<string>@ list()` <- FriendUtils.getFriends
- [ ] FriendUtils.clear / saveFriends / loadFriends / init: leave to the client

## timers (a type, not a namespace)

- [x] `Timer` script type <- TimerUtils: `hasElapsed(ms)`, `hasElapsed(ms, reset)`, `time()`, `timeExact()`, `reset()`, `setTime()`, `stopAfter()`
- [ ] AccTimerUtils (nanosecond one): `time()`, `timeExact()`, `reset()`, maybe same type with a flag

## clipboard `clipboard::`

- [x] `void copy(string)` <- ClipboardUtils.copyText
- [x] `string paste()` <- ClipboardUtils.getText
- [ ] ClipboardUtils.copyImage: skip

## hud `hud::` (not done yet)

- [ ] script HUD elements: `HudElement` base class like Module, draws with render:: at pixel coords, size set by the script (see chat about precreated components vs direct)
- [ ] automatic registration by extending DraggableHudElement on load / unload
- [ ] `float x()` / `y()` / `width()` / `height()` of its own draggable <- DraggableHudElement getters

## skip / not for scripts

- datatypes/* (BiMap, GlueList, DefaultList, tuples, StringUtil): java plumbing, angelscript has its own
- intefaces/* (IMinecraft, ITimer), Utility: plumbing
- NetworkUtils, HypixelApi: network access from scripts, decide later (sandbox)
- FileDialogUtils, FolderUtils: opens desktop dialogs/folders, no
- media/* (MediaTracker, MediaTrack, LyricsService, LyricsTrack): maybe a read-only `media::title()` / `artist()` / `playing()` later
- ShaderUtils, PanoramaUtils: too low level / menu only
- DraggableHudElement.update / clear / renderOverlay / renderGuides / renderContext / saveAll / loadAll: client internals
- misc/PacketList: no public methods
- ProgressBarEntry: internal to the progress bar manager

## events (handler goes on the script's module class)

handlers take NO arguments. data + cancel come from the `event::` functions, which work on the event being handled:
`void onPreMotion() { event::setYaw(90); event::cancel(); }`
`event::` has: cancel/setCancelled/cancelled, x/y/z/yaw/pitch/onGround/sprinting (+set), forward/strafe/jump/sneak (+set),
friction/setSpeed, jumpMotion, slowForward/slowStrafe, hitSlowDown/hitSprint, message/setMessage, key, packet (class name), partialTicks.
asking an event for a field it doesn't have is a script error. entity data works through `event::target()` (onAttack,
onMouseOver) and `event::entity()` (onKill, onEntityUpdate), mouse over range/expand work too. what is still missing: packets,
block, box.

format: handler — what it can read / change — cancel?

- [x] `void onEnable()` / `void onDisable()` (not events, ScriptedModule calls them)
- [x] `void onTick()` <- TickEvent (no data)
- [x] `onTick()`: same event, only if we want every handler to take its event
- [x] `onPreUpdate()` — nothing — cancel
- [x] `onPreMotion()` — get/set posX, posY, posZ, yaw, pitch, onGround, isSprinting — cancel
- [x] `onPostMotion()` — nothing
- [x] `onMove()` — get/set forward, strafe, jump, sneak, sneakSlowDownMultiplier
- [x] `onStrafe()` — get/set forward, strafe, friction, yaw + setSpeed (3 overloads) — cancel
- [x] `onJump()` — get/set jumpMotion, yaw — cancel
- [x] `onLook()` — get/set rotation (float[] yaw/pitch)
- [x] `onItemSlowdown()` — get/set strafeMultiplier, forwardMultiplier, useItem, sprintModification — cancel
- [x] `onHitSlowDown()` — get/set slowDown, sprint — cancel
- [x] `onBlockCollision()` — get world, block, blockPos, maskBoundingBox; get/set boundingBox — cancel (needs block + box types)
- [x] `onClientPacket()` — get/set packet (outgoing) — cancel (needs Packet type)
- [x] `onServerPacket()` — get/set packet (incoming) — cancel (needs Packet type)
- [x] `onAttack()` — target (public field, Entity) — cancel
- [x] `onLeftClick()` — nothing — cancel
- [x] `onRightClick()` — nothing — cancel
- [x] `onMiddleClick()` — nothing — cancel
- [x] `onMouseOver()` — get/set range, expand, movingObjectPosition
- [x] `onSendChat()` — message (public field, can change it) — cancel
- [x] `onKeyPress()` — getKey
- [x] `onKill()` — getEntity
- [x] `onDamage()` — nothing (you got hurt)
- [x] `onDeath()` — nothing (you died)
- [x] `onEntityUpdate()` — getEntity
- [x] `onWorldJoin()` — nothing
- [x] `onRender2D()` — partialTicks (public final field)
- [x] `onRender3D()` — nothing, no partialTicks on it (get it from mc.timer if needed)
- [x] `onRenderSky()` — getPartialTicks — cancel
- [ ] `onPlayerModel(PlayerModelEvent@)` — get player, model (needs ModelPlayer type, probably skip)
- [ ] GameStartEvent / GameStopEvent: fire before/after scripts exist, skip
