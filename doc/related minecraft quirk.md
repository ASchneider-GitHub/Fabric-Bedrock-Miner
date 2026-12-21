# Related Minecraft Quirks

## yHeadRot update delay when sending look packets

`net.minecraft.core.Direction#orderedByNearest` uses `entity.getViewXRot()` and `entity.getViewYRot()` to determine the nearest facing direction.

- `getViewXRot()` reads `xRot` from the player entity directly. It is updated as soon as `ServerboundMovePlayerPacket.Rot` is received.
- `getViewYRot()` reads `yHeadRot`, which is updated in `LivingEntity#aiStep` → `LivingEntity#tick`. So `yHeadRot` is NOT updated when the server receives a look packet; it lags until the player entity ticks.

### Impact on piston placement

If we send `ServerboundMovePlayerPacket.Rot(yaw, pitch, ...)` and then immediately call `useItemOn` to place a piston:

1. The server updates `xRot` (pitch) immediately.
2. The server does not update `yHeadRot` until the player entity ticks.
3. `PistonBaseBlock.getStateForPlacement` → `context.getNearestLookingDirection()` → `getViewYRot()` reads the old `yHeadRot`.
4. A horizontally facing piston gets the wrong facing on the server.

### How the mod handles it

- **Vanilla Fast** only places pistons facing UP/DOWN, which only depends on pitch.
- **Vanilla All Directions** sends the look packet, waits `waitServerTickPlayerEntityTicks` client ticks, then places the piston. While waiting, `ServerboundMovePlayerPacketMixin` forces the same rotation on every outgoing movement packet (`BlockPlacer.forcedRotation`), so normal movement doesn't undo it.
- **Carpet Accurate** encodes the facing in the hit position (Carpet's accurate block placement protocol), so no rotation is needed.
