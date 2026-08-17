# Commute Now — design

Status: **scaffold**. The architecture, models and UI are real; the two network sources are
stubbed behind interfaces and the app currently runs on fakes. This document is the thing to
argue with before the real logic gets written.

---

## 1. The one job

> Open the app. Before your thumb leaves the screen, know whether to walk to the stop or grab a
> bike.

Everything below is downstream of that sentence. Two consequences worth stating up front, because
they rule out a lot of otherwise reasonable designs:

- **No navigation.** One screen, no tabs, no list-then-detail. A tap to get to the answer is a
  tap too many.
- **No spinner-as-the-experience.** If the network is slow, you get stale numbers with an honest
  timestamp, not an empty screen. A glance app that makes you wait has already failed.

## 2. What's on screen

A single scrolling column, top to bottom in the order you actually need it:

```
  To work                                    [Flip] [Refresh]

  DEPARTURES
  N    Embarcadero                                     2 min     <- dimmed: 4 min walk
       Too soon to make it
  N    Embarcadero                                    11 min
       Live · on time
  KT   Chinatown                                      17 min
       Scheduled — no live data

  BIKES HERE
  Duboce Park · 3 min walk
  4  1 e-bike · 3 classic

  DOCKS THERE
  2nd St & Folsom · 2 min walk
  1  open docks
```

Three judgement calls in that layout:

**Unreachable departures stay visible but dimmed.** A train 2 minutes out when the stop is a
4 minute walk is not an option. Hiding it is worse than dimming it — a gap in the list reads as
missing data and you go check another app. `Departure.isCatchable` encodes this, with 60 seconds
of slack so a sprint doesn't count as catchable.

**Bike share is asymmetric.** At the origin you need *bikes*; at the destination you need *empty
docks*. A destination station with 18 bikes and 1 dock is a problem, and an app that shows "18
bikes" at both ends hides it. Hence two differently-shaped sections rather than one repeated
component.

**Realtime vs scheduled is always labelled.** A number with no provenance is worse than no
number, because you'll trust it. Scheduled-only departures are shown (they're still information)
and marked as such.

## 3. Data sources

### Transit — 511 SF Bay

```
GET https://api.511.org/transit/StopMonitoring
    ?api_key=<key>&agency=<operator>&stopCode=<code>&format=json
```

- **Auth:** free API key, requested at <https://511.org/open-data/token>. Quota-limited per
  account — check the current limit on your token page and set the refresh interval under it.
  This quota is the main reason for the caching rules in §5.
- **Format:** SIRI, JSON or XML. Operators are `SF` (Muni), `BA` (BART), `CT` (Caltrain), and so
  on; `GET /transit/operators` enumerates them and `GET /transit/stops?operator_id=` finds stop
  codes. Stop code discovery is a one-time setup chore, not a runtime call.
- **Known gotchas**, all of which have bitten people and are noted in the source stub:
  1. Responses carry a **UTF-8 BOM**. `String(bytes, UTF_8)` keeps it, and kotlinx.serialization
     then chokes on the leading character. Strip it before parsing.
  2. `MonitoredStopVisit` is conceptually a list but is not always serialized as a JSON array.
     Parse leniently rather than assuming.
  3. `ExpectedDepartureTime` is absent for scheduled-only vehicles. Fall back to
     `AimedDepartureTime` and set `isRealtime = false` — don't drop the departure.

**Why not Google Routes API?** It answers "how long will my journey take", which is the driving
question. For transit the useful question is "when is the next one and can I make it", which is a
stop-level realtime feed, not a routing call. 511 is also free and unmetered-ish where Routes is
per-request billed.

**Portability.** Everything 511-specific sits behind `TransitSource`. Another city means one new
implementation (GTFS-RT, Transitland, or an agency API) and no changes above that interface.
This matters more than it looks — it's the difference between "my commute app" and "an app that
stops working when I move".

### Bike share — GBFS

Public, keyless, free, and published by essentially every bike share system. Fetch order from the
system's auto-discovery URL:

| Feed | Contents | Cache |
|---|---|---|
| `gbfs.json` | index of the other feed URLs | a day |
| `station_information.json` | names, coordinates, capacity | a day — effectively static |
| `station_status.json` | live bike and dock counts | the feed's own `ttl` field |

Honouring the feed's `ttl` rather than inventing an interval is the correct behaviour and also
the polite one.

**Version handling.** Bay Wheels publishes **GBFS 2.3** (`system_id` `lyft_bay`, discovery URL
`https://gbfs.lyftbikes.com/gbfs/2.3/gbfs.json`, per MobilityData's
[systems catalog](https://github.com/MobilityData/gbfs/blob/master/systems.csv)). GBFS 3.0 renamed
`free_bike_status.json` to `vehicle_status.json` and made `name` a localized array. Read `version`
from the discovery document and branch on it — systems migrate on their own schedule and a hard
assumption will break on a Tuesday morning.

E-bike counts come from `vehicle_types_available`. When a feed omits it, report the total and
leave the e-bike figure at zero rather than guessing.

## 4. Data flow

```
SettingsStore ──> CommuteRepository ──> CommuteViewModel ──> CommuteScreen
                    │
                    ├── TransitSource   (per stop, in parallel)
                    └── BikeShareSource (origin + destination, in parallel)
```

The repository emits a `Flow<CommuteBoard>`: one board immediately in the loading state, then a
new board **per section as it resolves**. Each section carries its own `SectionState`, so 511
timing out leaves the dock counts on screen untouched. Nothing waits for everything — that
property is what the repository tests assert.

Per-section hard timeout is **4 seconds** (`CommuteRepository.FETCH_TIMEOUT_MS`). Past that you'd
rather see stale data labelled as stale.

One subtlety worth not regressing: a timeout arrives as `TimeoutCancellationException`, which
*is* a `CancellationException`. Catching cancellation generically would swallow real cancellation
and then try to send on a closed channel. The catch ordering in `CommuteRepository.section` is
load-bearing.

## 5. Freshness and caching

| Concern | Rule |
|---|---|
| Cold launch | Render last known board immediately from disk, dimmed, then refresh |
| Countdowns | Recomputed client-side on a 5s tick — no network, never stale by more than ~5s |
| Transit refresh | On launch, on resume, and on explicit pull — **not** on a timer, to respect quota |
| Bike share refresh | On launch and resume, bounded below by the feed's `ttl` |
| Failure | Keep the last good value, show it greyed with "updated 4 min ago" and the reason |

The countdown tick is the trick that makes this feel live on almost no requests: departure times
are absolute instants, so the screen can count down accurately for minutes without talking to
anyone.

## 6. Storage

DataStore (Preferences), two files:

- `settings.preferences_pb` — stops, docks, walk times, GBFS URL. Backed up.
- `cached_board.preferences_pb` — last good board for instant cold render. Excluded from backup;
  restoring a stale board onto a new device would show yesterday's commute as if it were live.

No account, no server, no analytics. All state is on the device.

## 7. Permissions and privacy

**v1 requests no runtime permissions at all** — not even location. Stops and docks are configured
once, so there's nothing to discover at runtime. `INTERNET` and `ACCESS_NETWORK_STATE` are the
complete manifest.

This is a deliberate trade: location would let the app pick the nearest stop automatically, but
for a commute you take every day the stops don't change, and "no permission prompts ever" is
worth more than saving a one-time setup step.

## 8. Cost

$0. The 511 key is free, GBFS is public, there's no backend. The only budget is the quota on the
511 token, which §5 is written around.

## 9. On the API key

The key goes in `local.properties` (git-ignored) and reaches the app via `BuildConfig`. Be clear
about what that does and doesn't buy: it keeps the key **out of the repository**, which is the
actual risk here. It does **not** keep it out of the APK — anyone with the built app can extract
it. For a free, quota-limited, personal, side-loaded app that's an acceptable trade. It would not
be if this were ever published.

## 10. What's real and what's stubbed

**Real:** Gradle setup, domain model, `SectionState` and the degradation behaviour, repository
orchestration and its concurrency, view model, the whole Compose screen, unit tests.

**Stubbed:** `FiveElevenTransitSource.departures` and `GbfsBikeShareSource.station` both `TODO()`.
`ServiceLocator.USE_FAKE_SOURCES` is `true`, so the app builds and runs end to end on
`FakeSources` — deliberately awkward fake data (an uncatchable train, a nearly full destination
dock) so the layout is exercised against the cases that matter.

**Also stubbed:** `SettingsStore` has only the in-memory implementation, so settings don't
persist yet and there is no setup UI. `CommuteSettings.PLACEHOLDER` has fake stop codes.

## 11. Roadmap

**v1 — the board.** Implement the two sources, DataStore persistence, and a setup screen.
That's a working app.

**v2 — a Glance widget.** This is the real endgame. "As soon as I open it" is a workaround for
the fact that you have to open something at all; a home screen widget showing the next two
departures and the dock count removes the launch entirely. The architecture already supports it —
the repository has no Activity dependency — so it's a widget module plus a WorkManager refresh
during commute windows, not a rewrite.

**v3 — the polish that earns its keep.**
- Service alerts from 511 (`/transit/servicealerts`) — a cancelled line is the one thing you most
  need to know and the one thing a departure board won't tell you.
- Direction auto-detect from time of day *and* which end you're at, once the widget exists.
- Walk-time calibration: the walk times are hand-entered guesses; they could be measured.

## 12. Open questions

1. **Which city and which stops?** The scaffold assumes Bay Area (511 + Bay Wheels) because it's
   the reference implementation, not because I know it's right. Different metro means a different
   `TransitSource` — the seam is there, but I should write the right one.
2. **Which agencies?** Muni only, or Muni + BART + Caltrain? Multi-operator works today (each
   `StopConfig` carries its own `operatorId`), it just changes how the departures section is
   grouped.
3. **Is the bike share half about Bay Wheels, or dockless scooters too?** GBFS covers both, but
   free-floating vehicles need a map and a radius rather than a named station, which is a
   different UI.
4. **Widget now or later?** If the widget is the actual goal, some of the v1 UI work is throwaway
   and it's worth reordering.
