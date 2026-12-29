# Test kit: all open Lutron fixes in one jar

This branch merges the seven open Lutron fix branches onto `main` so that they can be tested as one package.
It is only for testing and does not go upstream: each fix has, or will get, its own pull request.

| Item           | Value                                                                                                                                                                                                        |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Branch         | `test/lutron-all-fixes`                                                                                                                                                                                      |
| Jar built from | 9688d031a9                                                                                                                                                                                                   |
| Release        | [5.4.0_lutron_all-fixes-0.0.1](https://github.com/peterwoj/openhab-addons/releases/tag/5.4.0_lutron_all-fixes-0.0.1)                                                                                         |
| Jar            | [org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar](https://github.com/peterwoj/openhab-addons/releases/download/5.4.0_lutron_all-fixes-0.0.1/org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar) |
| SHA-256        | `68b3b52b1f8be81006508d58fa7306adc8e7c6382dcd0274c2b6f7fd84664311`                                                                                                                                           |
| Build          | 771 tests pass, no new static-analysis findings                                                                                                                                                              |

Commits after 9688d031a9 on this branch only add this file.

## What it contains

| Fix                                           | Bridge       | Upstream                                                       | Single-fix test build                                                                                          | Forum thread                                     |
| --------------------------------------------- | ------------ | -------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------------------------------------------------ |
| Tolerate malformed LEAP messages              | `leapbridge` | [#22872](https://github.com/openhab/openhab-addons/pull/22872) | [0.0.4](https://github.com/peterwoj/openhab-addons/releases/tag/5.4.0_lutron_leap-malformed-messages-0.0.4)    | [171362](https://community.openhab.org/t/171362) |
| Ignore malformed RadioRA RS232 feedback       | `ra-rs232`   | [#22870](https://github.com/openhab/openhab-addons/pull/22870) | [0.0.5](https://github.com/peterwoj/openhab-addons/releases/tag/5.4.0_lutron_radiora-malformed-feedback-0.0.5) | [171361](https://community.openhab.org/t/171361) |
| Never block in the telnet input listener      | `ipbridge`   | [#22931](https://github.com/openhab/openhab-addons/pull/22931) | [0.0.2](https://github.com/peterwoj/openhab-addons/releases/tag/5.3.0_lutron_telnet-reconnect-stall-0.0.2)     | none                                             |
| Time out IP bridge login prompts              | `ipbridge`   | not yet                                                        | [0.0.1](https://github.com/peterwoj/openhab-addons/releases/tag/5.3.0_lutron_ipbridge-login-timeout-0.0.1)     | none                                             |
| Keep telnet input flowing past long lines     | `ipbridge`   | not yet                                                        | [0.0.1](https://github.com/peterwoj/openhab-addons/releases/tag/5.3.0_lutron_telnet-long-line-0.0.1)           | none                                             |
| Deliver PRG responses to the current callback | `prgbridge`  | [#22932](https://github.com/openhab/openhab-addons/pull/22932) | [0.0.3](https://github.com/peterwoj/openhab-addons/releases/tag/5.4.0_lutron_prg-response-race-0.0.3)          | [171423](https://community.openhab.org/t/171423) |
| Stop PRG session threads on disconnect        | `prgbridge`  | not yet                                                        | [0.0.1](https://github.com/peterwoj/openhab-addons/releases/tag/5.3.0_lutron_prg-session-thread-leak-0.0.1)    | none                                             |

Two places were combined by hand and deserve the most attention during testing:

- `TelnetSession`, where the reconnect fix and the long line fix change the same read step.
- `PrgBridgeHandler` and `SocketSession`, where both GRAFIK Eye fixes change how the bridge connects and reconnects.

The jar has not been run in a real openHAB installation yet.

## Forum post

Category Add-ons › Bindings, tag `lutron`. Topic title:

```text
[lutron] Test build: all open Lutron fixes in one JAR
```

Post:

````markdown
I've combined all of my open fixes for the Lutron binding into one test JAR, and would like some testing from people with real hardware before the fixes are merged. If you've been swapping the single-fix JARs, this one replaces them.

**Who this is for:** anyone using one of these bridges.

- `leapbridge`: Caseta Smart Bridge and Smart Bridge Pro, RA2 Select, RadioRA 3, HomeWorks QSX
- `ipbridge`: RadioRA 2, HomeWorks QS, Caseta Smart Bridge Pro over telnet
- `ra-rs232`: RadioRA Classic
- `prgbridge`: GRAFIK Eye 3000/4000

## What changes

**LEAP**

- A hub message the binding doesn't understand is ignored. Before, it dropped the connection to the hub and reconnected.
- Missing data no longer turns into wrong values, such as a dimmer going to 0%.

**IP bridge (telnet)**

- The bridge no longer hangs after a reconnect.
- If the bridge accepts the connection but never asks for the login, it goes OFFLINE with the reason and the binding tries again. Before, it waited forever.
- Updates keep arriving after an overlong line, for example from noise on the link.

**RadioRA Classic**

- Damaged feedback lines are dropped instead of raising an error in the serial driver or changing the wrong Things.
- Feedback lines that arrive together are all handled straight away.

**GRAFIK Eye**

- The first status after the bridge connects is no longer lost, so the `scene` channel is right from the start.
- Quick reconnects no longer leave background threads running, and a disabled bridge stops trying to connect.

The JAR is based on the current development version, so it also has Smart Away and Pico battery status for the Caseta Smart Bridge.

## Trying it

The JAR is built against an openHAB 5.4 snapshot. It should also install on openHAB 5.3.0, but I haven't run it on either version yet. It won't load on 5.0 or 5.1.

1. Uninstall the Lutron binding from the add-on store if it's installed, and remove any other Lutron JAR from your `addons` folder, including my single-fix test JARs.
2. Download [org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar](https://github.com/peterwoj/openhab-addons/releases/download/5.4.0_lutron_all-fixes-0.0.1/org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar) and put it in your `addons` folder.
3. Your existing Lutron Things and Items carry over. Give the bridge a minute to come ONLINE.

The [release page](https://github.com/peterwoj/openhab-addons/releases/tag/5.4.0_lutron_all-fixes-0.0.1) has the SHA-256 checksums, the source, and a link to each single-fix JAR.

To go back, delete the JAR and reinstall the binding from the add-on store.

## What to check

**All systems**

- The bridge comes ONLINE and stays there, and your Items update and respond as before.

**LEAP**

- Each Pico and keypad button triggers its own channel.
- A discovery scan still finds your devices and occupancy groups. On RadioRA 3 it should also find the processor's virtual keypad.

**IP bridge**

- Restart the Lutron bridge, or unplug its network cable for ten minutes. It should come back ONLINE by itself, and Items should update again. With the default settings that can take about five minutes.
- Disable the bridge Thing while it is connecting. That should take a few seconds at most.

**RadioRA Classic**

- Dimmers, switches and phantom buttons only change when something really changed.
- On a bridged two-system setup, feedback reaches the Things of the right system.

**GRAFIK Eye**

- Disable and re-enable the `prgbridge`. Every control unit's `scene` channel should show the current scene straight away.
- Restart the interface, or unplug its network cable for a minute. The bridge should come back ONLINE by itself.
- Change the IP address on the Thing to a wrong one and back. The status should follow each change.

The IP bridge and GRAFIK Eye connections matter most here, because that's where several of the fixes change the same code.

To see what the fixes log, turn on DEBUG logging in the openHAB console:

```text
log:set DEBUG org.openhab.binding.lutron
```

and set it back with `log:set INFO org.openhab.binding.lutron` when you're done.

Please reply here with what worked and what didn't, plus your Lutron system and openHAB version. If something goes wrong, the log lines from around that time help a lot. Please check them for anything private before posting.

Pull requests so far: [#22870](https://github.com/openhab/openhab-addons/pull/22870) (RadioRA Classic), [#22872](https://github.com/openhab/openhab-addons/pull/22872) (LEAP), [#22931](https://github.com/openhab/openhab-addons/pull/22931) (IP bridge) and [#22932](https://github.com/openhab/openhab-addons/pull/22932) (GRAFIK Eye). The other three fixes follow once these are merged.
````

## Reply for the existing threads

Post this in the threads listed above, once the new thread is open.
Replace `THREAD_URL` with its address.

```markdown
There's now also a test JAR with all seven of my open Lutron fixes together, including the one from this thread: [org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar](https://github.com/peterwoj/openhab-addons/releases/download/5.4.0_lutron_all-fixes-0.0.1/org.openhab.binding.lutron-5.4.0-SNAPSHOT-all-fixes.jar).

If you use more than one Lutron bridge type, or just want everything at once, use that one instead of the JAR above. Please remove any other Lutron JAR first. The single-fix JAR stays available if you'd rather test this fix alone.

What to check, and the place for feedback on the combined JAR: THREAD_URL
```

## When a fix changes

1. Merge the updated fix branch into this branch, and `main` if it has moved.
1. Run `mvn clean install -pl :org.openhab.binding.lutron`.
1. Create the next `5.4.0_lutron_all-fixes-0.0.N` pre-release with the new jar.
1. Update the links and checksum in this file and in the forum post.
