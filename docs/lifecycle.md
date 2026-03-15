# Player Lifecycle

Use this pattern to avoid leaked tasks/viewers.

## On Join

```kotlin
manager.assign(player, lobbySidebar, buildReplacers(player))
```

## On Data Change

```kotlin
manager.addReplacers(player, mapOf("{online}" to onlinePlayerCount().toString()))
```

## On Quit

```kotlin
manager.remove(player)
```

`remove(player)` detaches the sidebar and stops active animation tasks.

