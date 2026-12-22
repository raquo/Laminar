# Writing tests

Conventions for tests in this suite.

## Framing

- Test desirable **behaviour**, not implementation details. Name the guarantee the test defends (e.g. "a move relocates the span without re-mounting its content") and explain the _why_ behaviourally, not the mechanism.

## The EventTracker fixture

`createEventTracker()` returns an [`EventTracker`](../src/test/scala/com/raquo/laminar/utils/EventTracker.scala). It records an ordered log of events. Build tracked things through it so their events are captured:

- `tracker.createDiv(id, mods*)` / `tracker.createSpan(id, mods*)` — a tagged element; logs `element-create:<id>` when built, `mount:<id>` / `unmount:<id>` on lifecycle.
- `tracker.text(id, source)` — a `text <--` whose every rendered value logs `text-update:<id>:<value>`.
- `tracker.receive(id, source)` — a subscription that logs `received:<id>:<value>` for every value. Use it to check whether an element's subscriptions are active, exactly once.
- `tracker.logRaw(event)` — push an arbitrary event string

Add more helpers to `tracker` as needed if you want to track more things in future tests. Instead of counters, prefer logs of events.

## Assertions should be thorough, strict, specific, and debuggable

For example, use `tracker.assertEvents` to assert specific sequences of events, instead of asserting the final state. We care a lot about not emitting unwanted or redundant events (e.g. we may want to assert that a moved element wasn't re-mounted).

Split the tests into `withClue` sections, or just consecutive groups of code separated with a simple `// --` comment. Put BOTH the code that triggers a step AND the assertions about it INSIDE the same group (e.g. inside the `withClue { ... }` braces) — don't leave the triggering emits/sets sitting above the `withClue` block; keeping them together makes the group's boundaries obvious at a glance. Each group should clear() the tracker's state at its end. This is in addition to asserting the desired final state, e.g. with `expectNode`.

When creating multiple tracked elements upfront, .clear() the tracker right afterwards so that we don't waste time asserting the _obvious_ elementCreated log entries. We do however want to assert elementCreated when it's Laminar or Airstream logic that determines if/when these elements are created (e.g. in a `signal.map` or `splitSeq` callbacks).

To be clear, in addition to the final DOM state we generally want to assert the lifecycles and events that happened to bring it there. 

Assertion messages should include enough details to pinpoint and diagnose the issue effectively if they fail.

## REFERENCE tests

When a test expects an inserter to behave like something that already works (usually a plain element, per [Inserters.md](Inserters.md) §1), pair it with a `REFERENCE: …` test that runs the same scenario with that baseline, differing in one thing only. It shows where the expectations come from, and it should pass before and after any fix – if it fails, the scenario is wrong, not the inserter.

## DOM shape and error paths

- Pair event assertions with `expectNode(...)` for DOM structure (`sentinel`, `div of "x"`, …).
- For error-path behaviour, wrap the triggering emit in
  `withCollectedAirstreamErrors { errors => …; assert(errors.size == n) }` and assert on the
  collected errors rather than letting them rethrow.
- Alternatively, call `assertUnhandledErrors(messages*)` at the end of a section to assert the exact messages of all errors reported since the previous such call, in order, or `assertUnhandledErrors()` to assert that there were none. A test fails if it leaves any errors that it doesn't assert. That includes failed assertions inside mount and unmount hooks: they're reported as unhandled errors, and don't interrupt the test. (`AsyncUnitSpec` has none of this.)
- Intruder reports (see [intruders.md](intruders.md)) are on in every test, and a test fails if it
  produces reports it doesn't intercept. For intruder tests, wrap the triggering emit in
  `withCollectedIntruders { intruders => …; assert(intruders.toList == List(x)) }`, asserting on
  the exact intruder nodes. Use `withoutIntruderCallbacks { … }` to test Laminar's default,
  where no intruder callbacks are registered.

## Mount and unmount hooks

Laminar calls the same hook from different code paths, depending on how its element is rendered. To test what hooks can do, extend [`LifecycleSpec`](../src/test/scala/com/raquo/laminar/utils/LifecycleSpec.scala), and run the test for all of its `Placements`, using `PlacementFixture`.

## Ordering is empirical

Exact teardown / swap order is behaviour worth pinning but not always obvious — e.g. `child <--` swaps **unmount-old-then-mount-new** (both self-replace and a takeover of a foreign span); an inserter tears down its content in **DOM order**, but unmounting the parent element unmounts its children in the order that they joined their owner, which can differ from DOM order. Write your best guess, run the spec, and encode the order the failure reports, with a one-line // #Note: comment explaining it.

## Misc style

- Cross-compiles to **Scala 2.13**: use `mods: _*` (NOT `mods*`) for vararg splices. The `x: _*` deprecation warning under Scala 3 is expected and intentional. Do **not** run the Scala 2 suite.
- Scaladoc comments on the test suite class itself should be short, and should explain the intent and scope of the tests at a high level, they should not duplicate the comments you add for individual tests. 
- Comments beginning with `--` must be **single-line** only (`// -- section --` is fine; no multi-line `--` comment blocks).
- When asserting a sequence of e.g. events, put each event on a new line.
- Sparingly, feel free to add very short (a few words max) comments next to some of those events explaining what they are, if/when this context is needed.

## Running

The working directory resets between commands, so always prefix the `cd` in the same compound command:

```bash
cd <project_directory> && sbt -batch -Dsbt.color=false "testOnly *YourSpec"
```

Use `"test"` for the full suite.
