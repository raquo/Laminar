# Laminar inserters: intended behaviour of dynamic children

## Purpose of this document

This is a consolidation task. Laminar is growing a more advanced algorithm for `children <--` that supports arbitrarily nested inserters (a dynamic inserter rendered _as an item_ of another dynamic list). Along the way we have hit a high rate of edge cases, inconsistencies, and outright bugs, in large part because there was no single written account of how Laminar is _supposed_ to behave when children are added, removed, moved, and updated — the intent was scattered across code comments and tests, and each change was being reviewed in isolation.

This document extracts and consolidates that intent into one place, so that:

- We (the author, and future contributors including future selves and AI assistants) can reason about correctness against a stated model rather than re-deriving it each time.
- Further work can start from the clean context of this document rather than from a long conversation.

It documents the _intended_ behaviour, and separately notes _known deviations_ (bugs, and cases where the ideal is provably unachievable). Where behaviour is suspicious, inconsistent, or of uncertain intent, it is flagged as such rather than presented as settled.

**This document is a draft for review.** The author will check whether the intent described here matches their own intent for Laminar, and refine from there. Nothing below should be treated as authoritative until that review happens — in particular, the "uncertain intent" flags are genuine questions.

### Scope

Everything reachable through the `com.raquo.laminar.inserters` package: `child <--`, `child.maybe <--`, `text <--`, `text.maybe <--`, `children <--`, `children.command <--`, static single nodes and static `Seq[Node]` as children, `onMountInsert`, and web-component slots as they interact with the above. The primary sources consolidated here are:

- The inserter sources in `src/main/scala/com/raquo/laminar/inserters/`.
- The behavioural test suites, especially `InserterMoveSpec` (the move/transfer taxonomy), plus `InserterTakeoverSpec`, `InserterRemountSpec`, `InserterExternalMutationSpec`, `NestedInsertersSpec`, and `InserterInvariantSpec`.

---

## 1. The north star: the plain-element analogy

The single most important principle, cited throughout the code (e.g. `NestedGroup.moveTo` scaladoc: _"mirroring how a plain element can be moved"_):

> **A dynamic inserter should behave like a plain element wherever possible.**

A plain Laminar element (`val el = div(...)`) can be referenced by multiple parents over time. You can move it from one parent to another; it takes its current children with it; it is not re-created; and if it is moved seamlessly (while it always has an active parent) it is not even re-mounted. A dynamic inserter (`val dyn = children <-- signal`) is likewise a _value_ that can be placed, moved, and re-placed, and should exhibit the same relocation semantics.

Concretely, the analogy dictates:

- **Identity is stable.** The same inserter `val` placed in a new location is _moved_, not rebuilt. (`DynamicInserter.apply` / `addToDynamicList` detect an already-placed group and call `NestedGroup.moveTo` instead of constructing.) This includes its slotted views: `Slot("p")(dyn)` is the same item as `dyn`, differing only in the slot, just like `Slot("p")(el)` and `el` (§9, `InserterIdentitySpec`). And it includes `onMountInsert`: an inserter rendered there lives in one place at a time too (§7).
- **A move carries current content, and only current content.** Moving a `div` relocates the children it currently has — it does not reclaim children that were previously removed or stolen from it. Moving a group relocates exactly the nodes currently in its span. See §5.
- **A seamless move does not re-mount.** When an element/group always has an active parent throughout the transition, its subscriptions/owner are _transferred_, not torn down and rebuilt, so no unmount/mount fires. See §6.
- **Last write wins for a contested node.** If two hosts both want the same node, whichever acts last owns it — exactly as re-parenting a plain element to B removes it from A. See §4.

Two operations must not be conflated (they answer different questions):

1. **Moving a group** (`moveTo`) — triggered by a re-emission whose payload _is_ the group (a list re-emitting `[G]`, or `G` applied to an element). It relocates the group's span. It says nothing about the group's _inner_ membership.
2. **Stealing / re-stealing a node** — governed by whichever list re-emits _that node_; last write wins.

Blurring these is a recurring source of bugs (see §5).

---

## 2. Vocabulary and the structural model

### Inserter
A `Modifier` that inserts child node(s). Static ones (a plain `ChildNode`, a static `Seq[Node]`) render once; **dynamic** ones (`DynamicInserter`) subscribe to an observable and keep updating. `DiffableInserter` is the subset that participates in `children <--` diffing (everything except `SlottableChildrenInserter`, which inlines its nodes individually — see §8).

### Sentinel nodes
Invisible comment nodes that mark an inserter's territory in the DOM. They are the mechanism that makes moves and external mutation survivable.

- **Leading sentinel** — every dynamic inserter has one. Content always lives _after_ it. It stays put for the life of the context; it is what lets a user move content between inserters, or externally remove an inserter's content, without the inserter losing its place. (`InsertContext.sentinelNode`.)
- **Trailing sentinel** — a stable end marker for the span. Present when EITHER: the inserter type is multi-node (`children <--`, `children.command <--` — `InserterType.needsTrailingSentinel`), OR the inserter is rendered as an item inside a `children <--` list (`_forceTrailingSentinel`). Absent for a plainly-applied single-node `child <--` / `text <--`.

Because of `_forceTrailingSentinel`, the trailing sentinel is **sticky**: once a `child <--` has been a list item it keeps its trailing sentinel forever, even after being demoted back onto a plain element (`InserterMoveSpec` "demote: a single-node `child <--` item retains its (sticky) trailing sentinel"). This is deliberate.

### Span
The stretch of DOM from an inserter's leading sentinel to its `lastNode` inclusive. `lastNode` is: the trailing sentinel if present; else the single content node _while it still sits right after the leading sentinel, and is still ours_; else the leading sentinel itself (empty span). That "still in place" guard matters: once another host steals the single tracked node (last-write-wins), the stale `contentMap` entry no longer reflects our span, so `lastNode` must not point at a node living under a different parent — it reports the leading sentinel (empty span) instead. "Still ours" is needed to account for a steal that leaves the DOM unchanged: the node is placed again exactly where it was, e.g. `host.amend(e)` when our span ends `host`. Only by looking at its owner can we tell apart this case (see "Ownership"). The DOM between the sentinels is the **single source of truth** for both the order and the membership of an inserter's current content.

A DOM walk steps over each child inserter's whole span at once by jumping to `lastNode.nextSibling`. This jump is DOM-accurate for every inserter that can appear in a `contentMap`: a plain node's `lastNode` is itself, and a _dynamic_ child is usually a `children <--` list item carrying a **sticky trailing sentinel**, so its `lastNode` is that sentinel — a real in-span node that is present even if the item's own content was stolen. The exception is a dynamic inserter living in an `onMountInsert` spot (§7): it's the spot's one `contentMap` item, without a trailing sentinel unless it was a list item before. Its `lastNode` can fall back to its single content node, but that fallback is guarded on the node still sitting right after the sentinel (§10 ⑥).

### InsertContext
The mutable per-inserter state describing its span: the sentinel(s), the current parent, the current slot, the last inserter type, and `contentMap`. One context per inserter. `onMountInsert` also has one context of its own, which holds whatever its callback returns on each mount, so that content survives unmount/remount (see §7).

### contentMap  (`stableFirstNode -> inserter`)
A **lookup index only.** It maps the stable first DOM node of each child inserter to that inserter, for O(1) identity lookup during diffing. It is explicitly **not** a maintained model of the DOM:

- Its **iteration order can differ from DOM order** (`children.command <--` Prepend/Insert/Replace mutate the DOM out of insertion order while appending to the map).
- It can **retain departed nodes** (a node stolen by another host stays in this map until the next emission reconciles it).

Therefore any operation that must act on the _current_ span (relocate it, re-slot it, tear it down) reads the **DOM**, walking sentinel-to-sentinel, not the map. The map is used only to recognise which nodes are "ours" and to fetch their inserters. A tracked node must also still be owned by our sentinel (or by our parking owner, §7) to count as ours (`InsertContext.contentMapItem`): without a trailing sentinel, or past a misplaced one, its DOM position doesn't prove it. That gap is the crux of the §5 bug class.

The two correct DOM-walk helpers are `InsertContext.removeContentMapNodesFromDom` (the destructive walk) and `currentContentInsertersFromDom` (its read-only twin). Any code that iterates `contentMap.forEach` to touch _live_ content is suspect (see §11).

### Ownership
A node's lifecycle (mounting / unmounting) follows its **owner**, which is chosen by whoever places the node, not derived from its DOM parent:

- Placed statically (`div(e)`, `el.amend(e)`, `ChildNode.apply`), a node is owned by the element.
- Placed by an inserter, a node is owned by that inserter's leading sentinel, a `SentinelNode`. The sentinel has a lifecycle of its own, like an element: it's owned by whatever placed the inserter (an element, or an enclosing inserter's sentinel).

The node types: `OwnerNode` has a `dynamicOwner` (elements, `RootNode`, sentinels). `ReactiveChildNode` also has a pilot subscription that follows its owner (elements, sentinels). `ParentNode` can be a DOM parent (elements, `RootNode`). Every `DomApi` insert / replace method takes the `owner` explicitly, and `ChildNode.maybeParent` is still the DOM parent. Every `ChildNode` also records its current owner, so an inserter can tell whether a node it tracks is still its content (`DiffableInserter.isOwnedBy`; a dynamic inserter answers for its leading sentinel). Without a trailing sentinel, this is the only way to tell our content from a node placed again where it was, since the DOM is the same (`InserterReplaceInPlaceSpec`). Only leading sentinels are `SentinelNode`s: trailing sentinels, text and comment nodes have no lifecycle.

An inserter's own subscription is the first one in its sentinel's owner, ahead of any content, so on every activation, the inserter updates its content before that content mounts – exactly like `div(child <-- signal.map(render))`. See §5 and §6.

### NestedGroup
The rendering vehicle for a `DynamicInserter` — used when it is applied plainly, when it is a `children <--` item, and when `onMountInsert` renders it (§7), to keep one consistent code path (state + subscription management in one place, and moveability between arbitrary contexts). It holds the leading sentinel (the group's lifecycle, see "Ownership"), the `InsertContext`, and the inner inserter's subscription (the first one in the sentinel's owner), and implements `moveTo` / `removeFromParent`.

### Stealing
When node/group X is tracked by inserter A but gets placed by inserter B, we say B _stole_ X from A. Steals happen because the observables feeding A and B propagate in some order, and the add (into B) can be processed before the remove (from A). Laminar's contract: **inserter code must never fail on the resulting stale state, and must self-correct on the next emission** (`InsertContext` scaladoc, lines 31–51). `removeFromDynamicList` is a no-op on parent mismatch precisely so a stale removal after a steal does nothing (`DynamicInserter.removeFromDynamicList`, `DomApi.removeChild` no-op on parent mismatch).

---

## 3. Adding and removing (the baseline)

### Add
A new item is inserted at the cursor position during diffing, its subscriptions set up, its content mounted. For a plain node this is one `insertChildAfter`; for a dynamic inserter it is `addToDynamicList`, which builds the `NestedGroup` (leading + trailing sentinels) on first placement.

### Remove (genuine)
An item that leaves the list is removed from the DOM and its per-item lifecycle torn down (`removeFromDynamicList` → for a group, `removeFromParent`: kill the inner inserter's subscription first, then remove the content, each node unmounting while still in the DOM, then remove the sentinels – the leading sentinel's owner is empty by then). Its content **unmounts exactly once**.

### Remove (no-op after a steal)
If the node/group is no longer under this parent (already stolen), `removeFromDynamicList` does nothing — the new host owns it now. This is the "last write wins" safety valve.

### Remove, keeping nested content (un-nesting)
Removing old content can leave specific items in place (_kept items_): an item that the caller's next state still uses stays in the DOM where it is, while the nested group around it is torn down, and the caller then moves it into its new place, without re-mounting it. Like moving a plain element out of a wrapper that's being removed, within the same parent. Used by `child <--` taking over a span that contains its new node (§7), by `children <--` removing an item that contains items the same emission keeps, and by `children.command <--` `ReplaceAll(newNodes, minimizeDiff = true)`. See [kept-items.md](kept-items.md) for the mechanism, its callers, and the contract that keeps kept items from being mistaken for intruders.

### External mutation
Laminar tolerates a user/third-party removing an inserter's node from the DOM directly: the next reconciliation walks the live span and simply doesn't find it, correcting the count (`InserterExternalMutationSpec`; `ChildrenInserter.updateChildren` count-correction, referencing issue #120). External _insertion_ into a bracketed span (between our sentinels) creates an intruder, which we treat like a foreign child of a plain element: left in place on every `children <--` update, moved along with its group (following its slot), and removed when the span's content is removed. Intruders are reported to `DomApi`'s intruder callbacks, of which there are none by default. If the trailing sentinel is misplaced, we report that, and stop treating the nodes past our content as intruders. External insertion into an unbracketed (`child <--`) span is silently treated as "the next sibling after our span" — we stop the walk there. See [intruders.md](intruders.md).

### Acting only on our own content
An inserter only removes or replaces nodes that are still its content (owned by its sentinel). A node that another inserter took may still be in the same parent, e.g. taken by a sibling `child <--`. The `InsertContext` walks skip such nodes (`contentMapItem`), and `children.command <-- Remove` / `Replace` check `isOwnContent`: `Remove` of such a node does nothing, and `Replace` reports, without inserting the new node (`InserterOwnershipSpec` "An inserter leaves alone a node that another inserter in the same element took from it").

### Refused placement
Placing an item can fail: an element moved into its own descendant (the DOM refuses), or a group moved into its own content (`moveTo` refuses, §5). The error is reported, and nothing changes. `DomApi` methods and `addToDynamicList` return whether they placed the item. On refusal, the inserter skips the item, as if it wasn't in the new list: the rest of the update is applied in its span. That holds for an item the inserter had before, too: it stays where it is now, and is no longer tracked. `children.command <--` checks `DomApi`'s results, and `children <--` checks `addToDynamicList`'s. A refused replacement leaves the old node in place and mounted: `child <--` keeps its current node, and so does `children.command <-- Replace`. When `child <--` can't replace (its previous node isn't in place), and for `onMountInsert`, the previous content is removed first, so a refusal leaves an empty spot until the next emission or mount (`InserterRefusedPlacementSpec`).

What the browser can refuse, for the node types that Laminar places (elements, text and comment nodes, into elements): a node that is the parent or contains it, also across shadow roots to their hosts (`HierarchyRequestError`), and a positional node that is not a child of the parent (`NotFoundError`). Text and comment nodes contain nothing, so they're only refused for a bad positional node. `DomApi`'s contracts:

- Every method reports a refusal as a `DomError`, and returns `false`, and the node keeps its recorded parent and owner (`setParent` is skipped).
- **`insertChildBefore` / `insertChildAfter`** report a reference node that's not in the parent. `DomTreeRaw.insertAfter` checks this itself, rather than appending when the reference has no next sibling, so a stale reference can't misplace a node silently. `insertChildAtIndex` and `appendChild` have no positional node.
- **`replaceChild`** checks everything the browser would refuse before its "will" steps, which would unmount `oldChild`: `oldChild` not in `parent` in the live DOM (`NotFoundError`, also when `oldChild eq newChild`), then `newChild` being `parent` or containing it (`HierarchyRequestError`, via `DomApi.raw.isDescendantOf`, which crosses shadow roots, and is O(1) when only one of the two is in the document). `oldChild eq newChild` in `parent` is a no-op that returns `true`, and keeps the node's owner and slot. After the checks, the DOM operation can only fail if an unmount callback run by the "will" steps moves these nodes.
- **`removeChild`** of a node that's not in `parent` (in the live DOM) is silent, and returns `false`. A removal asks for an end state that's already true, and inserters rely on this for nodes that were stolen from them. It checks the DOM parent, not the owner: callers that must not remove someone else's node check ownership themselves (see "Acting only on our own content").
- **A node that's running its own unmount hooks** can't be moved to a mounted owner. If a hook tries to, `willSetParent` throws, before anything changes in the DOM, so the node stays where it is, and whatever is unmounting it carries on as usual. All methods that place a node, and `NestedGroup.moveTo`, call `willSetParent` first. Known limitation: `replaceChild` unmounts `oldChild` before that, so if a hook calls it directly, `oldChild` remains in the DOM, unmounted. Inserters can't cause this, because events emitted in an unmount hook only reach them when the node is done unmounting. Other exceptions are pinned in `LifecycleReentrancySpec`, labelled "[known limitation]".
- The insert methods run the "will" step before the DOM operation, and only `replaceChild` checks first. The "will" step only changes anything when an active node moves into an inactive owner, or when the node is already unmounting (see above), so inserters normally don't hit this: they only place content while their sentinel is active. Static placement can, which is a known limitation (§10 "Resilience limitations").

---

## 4. Stealing and last-write-wins

When the same node or inserter instance is emitted by two different lists/bindings, the intended result is:

- **The item ends up in whichever list emitted it last** ("last write wins"), with the loser's tracking self-correcting on its next emission or no-op removal.
- **A same-transaction add-first ("steal")** — list 2 emits `[X]` while X is still in list 1, then list 1 emits `Nil` — is a **true transfer**: X moves to list 2 with **no re-mount** (`InserterMoveSpec` REFERENCE test, `probe(addFirst=true) == (1,0)`; and the many "add-first / steal" tests).
- **A remove-first move** — list 1 emits `Nil`, then list 2 emits `[X]`, in two separate transactions — **does re-mount** (`probe(addFirst=false) == (2,1)`). Nothing links the two transactions, so X is genuinely unmounted then re-mounted. This matches plain-element behaviour and is currently considered acceptable, though see #163 in §10 for the case where it is _not_ desired and only one direction is fixable.

Re-emitting a `child <--` / `text <--` / `text.maybe <--` whose node another binding stole **steals it back** (last write wins), covered by the three "re-emitting … steals its node back" tests.

Last-write-wins must survive a group **move**: relocating a group leaves a sibling-stolen node with its thief, but must not sever the inner list's _claim_ on it — when the inner list re-emits, it reclaims the node to the group's NEW host (`InserterMoveSpec` "last-write-wins survives a partial-span move").

---

## 5. Moving (the hard part)

Four distinct relocation scenarios, all of which should be **seamless (no re-mount)** because the moved thing always has an active parent throughout:

1. **Reorder within one list**.
2. **Transfer between two lists** (add-first steal) — `addToDynamicList` sees an already-placed group.
3. **Promote** a plainly-applied dynamic inserter INTO a `children <--` list, and **demote** a list item back onto a plain element (`element.amend(inserter)`, via `apply`). The trailing sentinel is added on promote and stickily retained on demote (§2).
4. **Steal-back / re-steal** — a group stolen into a sibling (or applied plainly to the list's parent), then re-emitted by its original list.

In all four, the list (or `apply`) calls `addToDynamicList` / `apply` on an already-placed inserter, just like it would to add a new one – the same way `setParent` both adds and moves a plain element. For a dynamic inserter, all four go through one entry point, `NestedGroup.moveTo`, so that the group always ends up in the same shape and lifecycle order as if it was created at its new place, regardless of how it was placed before:

- **All or nothing.** Like a DOM operation, `moveTo` (and `createGroup`, for a new group) checks everything that could make the placement fail before changing anything: an ownership cycle (below), and a reference node that's not in the new parent. After these checks, its DOM operations can't fail, so a group is never left half-moved (`InserterRefusedPlacementSpec` "A group is placed all or nothing").
- **No moving into itself.** If the new owner is the group's own sentinel, or is inside its content at any depth, `moveTo` reports a `DomError` and does nothing, like the DOM does for an element moved into its own descendant. Otherwise the group would own itself: a move into its own span never ends, and a move into its own content creates an owner cycle that never unmounts. The check walks up the new owner's chain of owners, only when the owner changes. Elements don't need it: under inserters' ownership, an element can only own itself if it's also its own DOM ancestor, which the DOM refuses (`InserterOwnershipSpec` "Ownership cycles"). The walk doesn't reach past parked `onMountInsert` content, a known limitation ([resilience.md](resilience.md)).
- **Shape first.** If the destination is a `children <--` list, `moveTo` ensures the trailing sentinel before moving. Without it, the list would treat the group's content as its own neighbouring items, and the group would treat the list's next items as its own content (`NestedGroupReStealSpec`).
- **Lifecycle around the move.** The group's owner changes like an element's does: `willSetParent` on the leading sentinel before the move, `setParent` after it (see "Lifecycle" below).
- **Same parent element** → a raw DOM reposition of the span, then a slot re-affirm on its live content (§9). The content keeps its parent and owner (the group's sentinel).
- **Different parent element** → `moveToParent`: relocate the span, update the content's parent (but not its owner), update `currentParentNode` + `currentSlotName` so future emissions target the new home.

### The governing rule for `moveToParent`

> **A move relocates exactly the nodes currently in the group's span, in DOM order — never the order or membership recorded in `contentMap`.**

This follows directly from the plain-element analogy: a moved `div` takes the children it has _now_, in the order they sit, and does not reclaim children that left it. Consequences the implementation must honour:

- **DOM order, not map order.** `children.command <--` builds its DOM out of insertion order, so the map lists nodes differently than the DOM. The move must preserve DOM order (`InserterMoveSpec` "a stolen `children.command <--` span preserves its DOM order").
- **Live membership, not map membership.** A node stolen out of the span by a sibling, or absorbed into the group's own nested `child <--`, has a stale map entry that the move must NOT drag back (the ④/⑤ bug class).
- **Nested spans move as a unit.** The DOM walk jumps by each inserter's `lastNode.nextSibling`, so an inner group (with its own sentinels) is stepped over whole and relocated by its own recursive `moveTo` (handles depth-2/3, ⑤).

Accordingly, `moveToParent` **snapshots the live span (via `currentContentFromDom`, which also includes intruders – see [intruders.md](intruders.md)) BEFORE moving the sentinels** (the walk starts at the leading sentinel, which is about to move), then re-adds each collected inserter in DOM order, then commits the new parent/slot. The move deliberately does **not** touch `contentMap` — stale inner tracking is tolerated and self-corrects on the inner inserter's next emission, matching existing behaviour.

### Lifecycle: the group moves like an element

A group's content is owned by its leading sentinel (§2 "Ownership"), so a move doesn't change the content's owner, only the sentinel's. `moveTo` applies `DomTree`'s protocol for a single node to the whole span: `willSetParent` on the leading sentinel, then the DOM move, then `setParent`.

- **Inactive → active** (e.g. taken out of an unmounted host into a mounted list): the group activates after arriving, so the inner inserter re-renders in the new place. Stale content travels with the span without mounting, and is dropped there; fresh content mounts once it's in the document. This is what happens to a `div(child <-- signal.map(render))` moved into a mounted parent. This matters beyond wasted events: stale content that mounts runs its own bindings, which can steal nodes from unrelated live lists and take them down with it when it's dropped (`NestedGroupActivationOrderSpec`, `InserterOwnershipSpec`).
- **Active → inactive**: the inner inserter stops and the content unmounts before leaving, while still in the document.
- **Active → active**: a live transfer, no events.
- Re-owning the sentinel first in every case would mount fresh content in the old (possibly detached) parent. Re-owning it last in every case would unmount content after it left the document.

The same ownership rule covers moves **within one element**: a node or group that becomes an inserter's content (taken from an earlier sibling, from another list, from an earlier modifier, or wrapped by a later dynamic item of its own list) is placed with that inserter's sentinel as its owner. So its pilot follows the inserter's subscription, and on remount the inserter can drop it before it mounts (`InserterOwnershipSpec`).

Moves can also happen while an owner is activating, e.g. a list that takes a later sibling of its element on remount. An activating owner already has a `maybeCurrentOwner` before it reaches each of its subscriptions (and a deactivating one still has it after it passed them), so the owner's state can't tell whether the node's pilot is active. Airstream's `TransferableSubscription.setOwner` decides whether a transfer is live from the pilot's own `activationState` instead, so the moved node is activated (or deactivated) correctly (`InserterOwnershipSpec` "… during activation …" / "… during deactivation …").

### Re-placing an inserter whose group was already torn down

If the previous host genuinely _removed_ the group (set `nestedGroupOpt = js.undefined`) and then the original list re-emits it, there is no group to move — it must be **placed afresh** (re-inserted + re-mounted), like a plain element that was removed and re-added. `addToDynamicList` builds a new group when there is none; the list's item count already counted this inserter (it was in the previous map), so the rebuild changes no count. This is the counterpart to "move the live span": when there is no live span, rebuild. Covered by `InserterMoveSpec` section 4d.

---

## 6. Lifecycle guarantees

- **No needless re-mount.** The headline guarantee of the #157 work: a move relocates a span and transfers subscriptions without re-running the inserter's observer or re-firing mount/unmount. Asserted pervasively via `EventTracker` (`InserterMoveSpec` "moving elements … never re-mounts them", "reordering never re-mounts items", the add-first/steal family).
- **Exactly-once unmount** on genuine removal; **zero** events on a steal that is later dropped by the thief only after the origin already un-tracked it (`InserterMoveSpec` section 4d, the "steals then drops" step).
- **Per-item lifecycle is preserved across a transfer** — the owner is transferred, not rebuilt, so per-item `onMount`/`onUnmount` and internal subscriptions stay live (`InserterMoveSpec` "add-first / steal keeps the item's per-item lifecycle intact").
- **Ordering is empirical but pinned.** Some teardown/swap orders are not obvious and are deliberately encoded by tests (see `notes/Testing.md`):
  - `child <--` self-replace swaps **unmount-old-then-mount-new**.
  - A `child <--` takeover of a _foreign_ span also unmounts the old content before mounting the new node. The node it keeps (§7) is neither unmounted nor re-mounted.
  - `children.command <--` `ReplaceAll` unmounts the leaving nodes before mounting the new ones. With `minimizeDiff = false`, all old nodes are considered "leaving", including those that are then re-inserted.
  - An inserter tears down its content in **DOM order**, like relocation (§5), since it walks its span rather than `contentMap`. Unmounting the parent element instead goes in the order that the items joined their owner, which a reorder within the span doesn't change (`InserterExternalMutationSpec` "the orphaned `b`" step) – see §11.
  - `Replace` (command) unmounts the old node then mounts the new (`InserterMoveSpec:1718`).
  - An inserter's content mounts **at the inserter's position** among its element's subscriptions, right after the inserter's own subscription, on first mount and on remount alike: `div(child <-- x, onMountCallback(...))` mounts `x` before calling the callback, like `div(x, onMountCallback(...))` (`InserterOwnershipSpec`). Likewise, unmounting walks each inserter's owner in registration order, so a kept item unmounts after the list's older items.

  These orderings are "behaviour worth pinning but not sacred" — if an implementation change flips one and the new order is still coherent, the test encodes the new reality with a `#Note`.

- **Content survives unmount/remount** in a shared `onMountInsert` context, and reconciles against values that changed _while unmounted_ (`InserterRemountSpec` — the `text.maybe`, `child.maybe`, `children <--` remount-reconcile cases; this is where #201 lived).

---

## 7. `onMountInsert` and the shared context

`onMountInsert` is a spot: a `DynamicInserter` applied to the element, whose group is created right away (reserving the position), and whose `insertFn` calls the callback and renders the returned inserter into the spot's context (`Inserter.renderOnMount`), on every mount. As for any group, the spot's own subscription is the first one in its sentinel's owner, ahead of its content, so on remount the callback runs (and the new inserter re-renders) before the retained content mounts – with async readiness too, see "Async readiness" below. `MountContext.owner` comes from that sentinel's owner, which lives exactly as long as the element is mounted.

The spot's context persists across mounts, which gives intuitive persistence: `onMountInsert(_ => child <-- stream)` keeps the last emitted child in the DOM across unmount/remount. Static content (`onMountInsert(_ => el)`, a `Seq` of nodes) is rendered into the spot's context directly. A dynamic inserter is placed into the spot as a group, the spot's one content item, like a `child <--` child (`DynamicInserter.renderOnMount`). So `onMountInsert(_ => dyn)` has two sentinels: the spot's, then `dyn`'s. When the callback returns a dynamic inserter:

- **The same inserter as last time** (a `val`): its group is already in the spot. It stopped and resumes with the spot on its own, keeping its content. `renderOnMount` only re-affirms its slot.
- **An inserter whose group lives elsewhere** (in another element, list or spot): its group is moved into the spot with `moveTo`, with its content, like `onMountInsert(_ => el)` takes `el` (§1). The spot's previous content is removed first, except this group if it's nested in there.
- **An inserter without a group** (typically a new instance on every mount, `onMountInsert(_ => child <-- s)`): its new group **takes over** the spot's previous content in place, without moving or re-mounting it. If that content is a dynamic inserter's group, the new group takes that group's place (`NestedGroup.TakeOverGroup`: the old group is stopped, its content adopted, and its sentinels removed; the old inserter no longer lives anywhere, so placing it elsewhere later starts it afresh). Otherwise, it adopts the spot's static content (`NestedGroup.TakeOverContent`). Either way, the adopted content goes in the new inserter's slot, as if it had rendered it. See `InsertContext.adoptContentOf`.

Note the asymmetry between the last two cases: a different inserter takes over the previous content only if it has never been placed (or its group was torn down since). One that brings its own content replaces the previous content instead, like an element would.

Placing a dynamic inserter that lives in a spot elsewhere is an ordinary group move: the spot keeps a stale `contentMap` entry, which its DOM walks ignore (§2).

Takeover gives the new inserter the previous content to reconcile against, so one inserter type can take over content previously populated by a different type; the rules:

- Switching TO `child <--` / `text <--` clears prior multi-node content down to (at most) the one node being kept, and drops the trailing sentinel.
- Switching TO `children.command <--` clears any content left by a _non-command_ inserter (commands can't patch foreign content to a target state), but **preserves** content it built itself across a mere remount, and preserves content built by a _different_ command inserter (`InserterTakeoverSpec` "children.command → children.command (different inserter) keeps the previous content").
- A takeover that tears down a span reports and removes an externally-inserted intruder ([intruders.md](intruders.md)).
- A takeover does **not** blindly tear down everything: `children <--` (a,b) → `child <-- b` keeps b mounted and unmounts only a (`InserterTakeoverSpec`). This holds even if b is nested inside one of the list's dynamic items, at any depth: those items are torn down around b (§3 "un-nesting").

### Async readiness (web components)

**What "async" means.** Some web components aren't ready as soon as they're in the DOM: their definition may be loaded lazily, and Lit / Shoelace / Stencil components render their own DOM asynchronously, e.g. once Lit's `updateComplete` promise resolves. So `onMount*` hooks wait until the element is defined and reports that it's ready (`DomApi.whenElementReady`, #73), so that e.g. `onMountFocus` can focus it. For plain elements, and for components that are ready already, there's no wait: the callback runs right away, during the mount. With the async kind, it runs later, after the element has mounted.

**The problem.** Take `sl.Card(onMountInsert(_ => child <-- userStream.map(renderUser)))`. On the first mount, the callback returns inserter #1, which renders user A. The card unmounts and later remounts. The spot keeps A in the DOM (see above), and the card's second callback returns a new inserter #2, which takes over A. With sync readiness, #2 does that before A mounts, so A just mounts again, and #1 never runs again. With async readiness, A, and inserter #1 with it, would mount right away, before the callback runs. Until then, #1 keeps rendering `userStream`'s events, even though that mount is over: it may use that mount's `MountContext.owner`, which is dead, and so may anything else the first callback built (wrappers like `div(child <-- ...)`, element bindings). Then #2 takes over content that's already mounted, which unmounts and re-mounts it.

**The goals.**

- `onMountInsert` should be transparent: its content behaves like it would outside of it. E.g. like `div(child <-- stream)` across a remount, the spot keeps the stream's last child until the next event.
- Async readiness behaves like sync readiness, only later: nothing the previous callback built runs before the callback has run, and then the same events happen, in the same order.
- The sync path doesn't change.

**The solution: park the spot's content while the wait is async.** When the spot's subscription finds that it has to wait (the callback didn't run synchronously), it moves its content to its own parking owner (`InsertContext.transferContentToOwner`), a sentinel that's never placed, so never active. The content stays in the DOM, but doesn't mount, so nothing in it runs. This happens before the content would have mounted: the spot's subscription is prepended in its sentinel's owner, so no mount or unmount events fire. Once the callback has rendered, the spot un-parks whatever content is left, moving it back to the spot's sentinel, where it mounts, as it would have on a sync remount. (The new inserter re-owns what it takes over, but static content kept in place, e.g. a static list returned again, is only re-owned by the un-park.) With sync readiness, nothing is parked, and the un-park is a no-op. While parked, the content still counts as the spot's own: the spot's context remembers its parking owner.

Details and caveats:

- **Unmount before ready**: the content stays parked, and the pending callback is skipped. A later mount waits again, or un-parks right after the callback if readiness is sync then.
- **A parked group placed elsewhere** while waiting moves out of the spot, like any group, and mounts there. The un-park doesn't touch it, unless the callback brings it back.
- **Stale content during long waits.** Parked content shows its pre-unmount state, and its Laminar handlers and bindings don't run until the callback has run. Within microtasks (plain Lit), nothing is observable. During longer waits (a lazily loaded component definition), the user can see stale content, and native input still works, so uncontrolled state (e.g. a text input's value) can drift from what bindings would set.
- **Kept static items can mount in a different order** than with sync readiness, if the new list reorders them. The DOM order ends up the same, and each item mounts exactly once, it's the order of mount callbacks that differs. With sync readiness, new items mount as they're inserted, then kept items in the spot's subscription order. With async readiness, new items and the kept items that the render moves mount as they're inserted or moved, in render order, and the other kept items mount on un-park, in DOM order. E.g. `List(a, b, c)`, then `List(c, a, d)` on remount, mounts `d, a, c` with sync readiness, and `c, d, a` with async readiness. Lists whose kept items are never reordered mount in the same order either way. Accepted: matching the sync order would need the render to own its content with the parking owner, a wide change in the inserter algorithms, for a narrow case.

Pinned by `OnMountInsertAsyncSpec` (readiness controlled by the test) and `OnMountInsertAsyncPromiseSpec` (a real `updateComplete` promise).

### The `setNextInserterType` invariant
Whenever there is no trailing sentinel, `contentMap` holds **at most one** node. The guard in `setNextInserterType` throws if we ever switch to a trailing-sentinel type while lacking a trailing sentinel but already holding >1 content node (we wouldn't know where the pre-existing content ends). This is structurally unreachable via the public API; `InserterInvariantSpec` pins both the near-miss safety and the white-box guard firing.

---

## 8. Per-inserter-type reference

| Inserter | Trailing sentinel? | contentMap entries | Notes |
|---|---|---|---|
| `child <--`, `text <--`, `text.maybe <--`, plain `ChildNode`, `SlottableChildInserter` | No (unless made a list item → sticky) | 0 or 1 | `SimpleType$`. Single-node fast paths. Only elements are slotted: comment nodes are skipped silently, text nodes are reported (§9). |
| `children <--`, static `Seq[Node]` (`SlottableChildrenInserter`) | Yes | 0..n | `ChildrenType`. Diffed by `updateChildren`. |
| `children.command <--` | Yes | 0..n | `ChildrenCommandType`. Imperative; builds DOM out of map order; tracked in `contentMap` but cleared when taking over a non-command type. |

Special cases:

- **`SlottableChildrenInserter` is the only non-`DiffableInserter`.** It has no stable unique identity (no sentinel, first content node not unique), so it stays transparent to diffing: it writes its nodes _individually_ into the map (as bare nodes, or `SlottableChildInserter` wrappers if slotted) rather than itself. The diff then handles them as ordinary nodes. `NestedInsertersSpec` "static seq item" and the mutable-collection resilience test cover it.
- **`SlottableChildInserter`'s `stableFirstNode` is an intentional abstraction leak** — it equals the wrapped node's `ref`, colliding with the bare `ChildNode`'s identity. Tolerated because the only difference is the slot, and `updateChildren`'s same-inserter branch always re-applies the incoming inserter's slot for exactly this reason.
- **A `DynamicInserter`'s slotted views share its identity the same way.** `withSlotName` returns a new `DynamicInserter` over the same `DynamicInserter.Core` (`insertFn`, sentinel, current group), with its own slot name. So all views have the same `stableFirstNode`, and placing any of them places the one group. Each view's methods resolve the slot from that view's own slot name.
- **`text <--` reuses `ChildInserter.switchToChild`** for structural changes but updates `textContent` in place on subsequent same-node emissions (no node churn).

---

## 9. Slots (web components)

Slotting sets the `slot` attribute on a child so a web component's shadow DOM can distribute it into a named slot. The slot is a property of the **insertion mechanism, not the node** (hence `SlottableChildInserter` wrapping rather than making elements slottable).

### Only elements are slotted

Slotting applies to elements only. The other node types opt out explicitly:

- **Comment nodes are never slotted** — `CommentNode.applySlot` is a silent no-op. (This is what lets sentinels sit inside a slotted span without themselves being distributed; a comment carries no `slot` attribute.)
- **Text nodes can't be slotted** — the DOM only slots elements. Our API doesn't prevent putting text into a `Slot`, so `TextNode.applySlot` reports every attempt, and the text falls into the default slot. Text inserters (`text <--`, `text.maybe <--`) pass their slot like `child <--`, so it's reported on first placement and on every re-placement (move, steal, reconcile). In-place text updates aren't reported, but can't hide a slot change. Pinned in `TextInserterSlotMoveSpec`.
  - _Why we allow it:_ rejecting text at compile time would need element-typed variants of all inserters and renderables, a big breaking change for little gain, and we'd still need the runtime check.
- **Elements** (`ReactiveElement.applySlot`) are the only nodes that actually get a `slot` attribute written.

### Two ways to set an element's slot, and who wins

There are two independent mechanisms:

1. **`Slot(name)(...)`** — the web-component slot destination. `Slot.apply` makes a slotted view of each inserter with `withSlotName(name)` (same identity as the inserter, §8), so on insertion the destination applies `name` to the child (`applySlot`). Call this the _Slot-applied_ slot; the element records it in `_appliedSlotName`.
2. **`slot := "x"` / `slot <-- signal`** — the user setting the `slot` attribute directly. `SlotHtmlProp.set` writes the attribute AND calls `forgetAppliedSlotName()`, clearing `_appliedSlotName` so the Slot no longer regards itself as the manager.

**Between these two it is last-write-wins** (`ReactiveElement._appliedSlotName` scaladoc says so explicitly; `SlotAttributeStealingSpec` pins it — "Ownership is last-write-wins, like element-stealing"). Concretely:

- The Slot applies its slot when it inserts/reconciles the element; a manual `slot :=` / `slot <--` write after that overrides it (and forgets the Slot record). A later Slot reconcile that touches the element (a reorder, a re-diff, a move into another Slot) is a fresh Slot write that overrides again and restores the Slot's slot — **without re-mounting** (`SlotAttributeStealingSpec` "a slotted-list reconcile re-asserts the Slot's slot over a manual override"). A subsequent `slot <--` emission overrides once more. Each write simply wins in turn.
- So `_appliedSlotName` is **not** an ownership lock — it is bookkeeping with two jobs: (a) **dedup** redundant Slot re-writes (`applySlot` skips the DOM write when `_appliedSlotName.contains(newSlotName)`), and (b) **scope the move-out cleanup**: when an element leaves a Slot (destination slot is `js.undefined`), `applySlot` clears the `slot` attribute _only if the Slot applied it_ (`_appliedSlotName.isDefined`). A user's manual slot (which cleared `_appliedSlotName`) therefore survives the element leaving the Slot — the user manages it now.

### Innermost `Slot` wins (a separate rule, resolved earlier)

Distinct from the last-write-wins contest above: when a slot could come from an inserter's _own_ `Slot` wrapper vs. the _destination list's_ slot, the inserter's own slot wins (`slotName.orElse(listSlotName)`, applied throughout `addToDynamicList` / `applySlot` / `moveToParent`). This picks the effective slot name _before_ `applySlot` runs; that name then contests with any user `slot :=`/`<--` on the element under last-write-wins.

### Persistence and live-span re-slotting

- A dynamic inserter's slot is **persistent**, not just applied to current content: it is stored on the context (`currentSlotName`) so future emissions are slotted the same way. A `NestedGroup` move resolves the destination list's slot against its own and stores the result, redirecting the inner inserter's future emissions.
- Re-slotting on a move/diff reads the **live DOM span**, never `contentMap` — so a node that has left the span is never re-slotted out from under its new host. `NestedGroup.applySlot` walks the live span (`forEachContentInDom`) and skips departed nodes; `updateChildren`'s same-place branch also re-affirms slot, because a different wrapper may now slot the same node. Covered by `SlotSpec` "re-slotting a moved group re-slots only its live span, leaving a sibling-stolen node's slot with its new host" (a re-steal between two sibling `Slot`s hits `NestedGroup.applySlot` via `NestedGroup.moveTo`'s same-parent branch).
- **A group's content is re-affirmed like a plain item.** Whenever a list places, re-places, or reconciles in place a dynamic inserter item (and whenever such a group is moved, within or across parents), `NestedGroup.applySlot` re-affirms the effective slot on every node of the group's live span, even if the slot name didn't change. So the last-write-wins contest above behaves the same whether an element is a direct list item or sits inside a nested group, and regardless of which move path was taken. There is deliberately no "slot name unchanged" shortcut: it would let a manual `slot :=` on a group's content survive a reconcile that restores it on a plain sibling. Protecting stolen nodes is the live-span walk's job, not the shortcut's. Pinned by `SlotAttributeStealingSpec` "a slotted-list reconcile re-asserts the Slot's slot over a manual override on a nested group's content".

---

## 10. Known deviations from the ideal

### Accepted limitations

- **Issue #163 — moving an element between two sibling `child <--` bindings re-mounts in one direction only.** When one element is shown via one of two independent `child <--` bindings toggled by a single signal, whether the toggle re-mounts is _order-dependent_: the binding that GAINS the element must fire before the one that LOSES it for the transfer to be seamless. When the losing binding fires first, the element is detached to `None` (unmount) before re-attachment (mount). This is inherent to synchronous propagation order; a `delaySync` workaround only fixes one direction. Characterized (not "fixed") in `InserterMoveSpec` "CHARACTERIZATION (issue #163)". The `probe(addFirst=false)` remove-first re-mount in the REFERENCE test is the same underlying limitation.

- **Re-wrapping a nested node into a NEW nested inserter can re-mount it.** `children <--` (nested `child <-- b`, a) → (a, NEW nested `child <-- b`): reconciliation removes the leaving item before it reaches the new one, and nothing is known about the new inserter's content until it subscribes, so b can't be kept (§3 "un-nesting"), and is unmounted, then mounted again. If the new inserter comes BEFORE the leaving item in the list, it takes b before the old item is removed, which is seamless. Fixing the general case would require deferring the teardown of leaving items until the end of reconciliation. Characterized in `InserterMoveSpec` "CHARACTERIZATION: re-wrapping a nested node…".

### Known bugs

None at the moment.

### Resilience limitations

Laminar recovers from many programmer errors, but not from all of them, and we don't consider the remaining cases bugs: handling them would be expensive, and often no outcome would be fully correct. [resilience.md](resilience.md) collects the known cases, e.g. moving a node or an inserter into something inside it while that thing is not mounted yet.

---

## 11. Suspicious / uncertain intent (flagged for review)

These are places where the code's intent is unclear, defensive-but-untested, or potentially inconsistent. They are questions for the author, not assertions of bugs.

- ✅ **Error-report vs. warning for intruder nodes.** `removeContentMapNodesFromDom` sends an unhandled Airstream error when it finds an untracked node inside a bracketed span. Should we do that, or should we work around it silently? _Resolved: we treat intruders like foreign children of a plain element, and report them only to the intruder callbacks that the user registers (none by default, since page translators and browser extensions would make the reports noisy) – see [intruders.md](intruders.md)._ They're reported wherever they are in a `children <--` span, on every update, move along with their group, and are removed with the span's content. Normal Laminar usage never produces an intruder report; the one case where Laminar leaves an untracked node in a span is kept items, covered by their contract ([kept-items.md](kept-items.md)). Pinned in `InserterIntruderSpec` and `InserterExternalMutationSpec`.
- ✅ **Intruders and slots.** Should an intruder get its group's slot when the group moves into a slot? _Resolved: yes, when the group's slot changes, an element intruder follows it, unless its slot differs from the group's previous slot – see [intruders.md](intruders.md) "Slots"._ Otherwise, moving the group would leave the intruder in the web component's default slot, which is like not moving it at all. We don't touch intruders' slots when the slot doesn't change, which would fight their authors. Text node intruders can't be slotted, and end up in the default slot. Pinned in `InserterIntruderSpec`.
- **A misplaced trailing sentinel is only partly detected.** Walks check that the trailing sentinel is still after each untracked node they meet, and if not, report a `MisplacedSentinel` error and stop treating untracked nodes as intruders: the teardown, move and listing walks leave them alone and keep looking for our own items, and the `children <--` diff only finishes removing its old items ([intruders.md](intruders.md) "A misplaced trailing sentinel"). Not covered: a trailing sentinel moved further down the same parent (the nodes before it look like intruders), and `NestedGroup.moveTo` within the same parent, which moves the nodes up to the trailing sentinel without checking it, and fails if it's gone. _Flagged: full detection would need e.g. checking the order of all sentinels, or a back-pointer from every DOM node to its Laminar node._
- ✅ **Is teardown order `contentMap` iteration order?** The concern was that teardown followed the map's iteration order, which matches DOM order for most inserters, but not for `children.command <--`, and nothing keeps it in sync. _Disproved: no teardown iterates `contentMap`, it's only used for lookups._ When an inserter removes its content, it walks its DOM span from the leading sentinel (`InsertContext.removeContentMapNodesFromDom`, and the `children <--` diff's `removeOrSkipItemAtCursor`), so its content unmounts in **DOM order**, for every inserter, consistent with relocation. Unmounting the _parent_ element is a different mechanism that inserters don't drive: each owner's `DynamicOwner` deactivates its children's pilot subscriptions in the order that they were added to it. That's the order the children joined that owner, which can differ from DOM order: a reorder within the same span keeps the owner, so it doesn't change the order, and an item that external code removed from the DOM still unmounts in its old place in that order (`InserterExternalMutationSpec`).
- **`parentNode` mutability on `InsertContext`.** `currentParentNode` is mutable solely to support a `NestedGroup` move between lists, and the author notes (scaladoc) this is a shape they'd like to isolate to `NestedGroup` but can't given `insertFn`. _Flagged as known technical debt, not a bug._
- ✅ **The `removeFromDynamicList` "probably" genuine-removal comment.** `DynamicInserter.removeFromDynamicList` distinguishes genuine removal from a post-steal no-op by comparing `leadingSentinel.parentNode == parent.ref`. The `#Note: stealing can also happen without changing parent!` block reasons (with two "I think…"s) about why same-parent steals still don't reach this path. _Confirmed safe, and the "I think…"s hold — in fact more strongly than the comment states: after ANY steal the stolen group's span physically leaves the origin list's walked region (a sibling/cross-parent thief relocated it into the thief's span; a child thief nested it inside that child's span, which the origin's sentinel-to-sentinel walk steps over via `lastNode`), so the origin never calls `removeFromDynamicList` on it at all — the `else` no-op branch is not the mechanism that saves the sibling case; not-calling is. Both callers (`ChildrenInserter.updateChildren`, `InsertContext.removeContentMapNodesFromDom`) only ever look up a group by a node currently in their own span, whose `leadingSentinel.parentNode` is therefore always `parent.ref`, so the `else` branch appears structurally unreachable and is untested: instrumenting the whole inserter suite recorded 18/18 calls with `parentNode == parent.ref`, zero no-ops. Pinned (observably) by `InserterMoveSpec` section 4b-bis — a same-parent sibling, cross-parent sibling, and child-inserter steal each followed by the origin's removal, none tearing the group down. The `addToDynamicList` comment says so, and `removeFromDynamicList` keeps the `else` as a defensive no-op, commented as such._
- ✅ **`child <--` clears stale tracked nodes AFTER inserting the new one** (`ChildInserter.switchToChild`, replace branch). _Disproved: there are never any stale nodes there, so nothing unmounts after the new node mounts._ The replace branch needs `maybeLastSeenChild`, which is local to the inserter's subscription, so it only runs after that subscription's own previous emission, which left exactly one tracked node, the one being replaced. The first emission after any mount, takeover or type switch has no last seen child, and goes through the other branch, which clears foreign content _before_ inserting. Nothing else writes to the context's `contentMap` while the subscription lives (`adoptContentOf` runs before the new inserter subscribes). The call after `replaceChild` is bookkeeping only: it points `contentMap` at the new node. Instrumenting the suite recorded 200/200 replace-branch calls with exactly one tracked node.
- ✅ **Slot cleanup can wipe a user's manual slot in one conflicting-instructions case.** `ReactiveElement.applySlot(js.undefined)` clears the `slot` attribute when `_appliedSlotName.isDefined`. If an element carries BOTH a `Slot()` wrapper and a manual `slot :=`, and the `Slot()` write landed last (so `_appliedSlotName` holds the Slot's name), then moving the element out of the Slot removes the attribute entirely — dropping the user's manual slot too (`ReactiveElement.applySlot` comment: _"Technically this CAN also clear the `slot` attribute set by the user manually … only if the user provided conflicting `slot :=` and `Slot()` instructions"_). _Reviewed and confirmed acceptable — an intended edge of last-write-wins, not a bug._ Once the Slot's write lands last, the DOM attribute already holds the Slot's name (each `setAttribute` is paired with the `_appliedSlotName =` assignment), so the manual value was overwritten at that point, not at move-out; and only the Slot's name is remembered (`_appliedSlotName`), never the prior manual value, so restoring it on move-out is impossible without storing extra state purely to service a self-contradictory instruction. The alternatives are worse: keeping the stale `prefix` would distribute the element into a slot its new host never asked for, so clearing to the default slot is correct. The clean path already works — when the manual `slot :=` lands last it calls `forgetAppliedSlotName()`, so `_appliedSlotName` is `js.undefined`, the move-out guard is false, and the manual slot survives. All three cases are pinned in `SlotSpec` ("a Slot wrapper overrides a manual slot attribute, and moving out clears it entirely"; "a manual slot := that lands after the Slot survives moving out of the Slot"; "leaves a manual slot attribute untouched on an element that never entered a Slot"), alongside `SlotAttributeStealingSpec` for the ping-pong between the two writers.
- ✅ **Slot is applied after `willSetParent`.** `DomTree` had `#TODO[Integrity] should we apply the slot before or after willSetParent?` at the insertion sites. _Resolved: after is correct, and that's what all insert methods (and `replaceChild`) do._ `willSetParent` only acts when the element is unmounting, by running its unmount hooks, which should see the element as it was in its old place, old slot included. Mount hooks run in `setParent`, after the DOM operation, so they see the new slot either way. Pinned in `SlotSpec` ("unmount hooks see the element's old slot, and mount hooks see its new slot"). Separately, the insert methods apply the slot before the DOM operation, so an element that the DOM refuses keeps the slot it was going to get, in its current place: it can move to another slot of its current web component. `replaceChild` applies it after its checks, so it doesn't have this issue. A known limitation ([resilience.md](resilience.md)).
- ✅ **Moving an element from its own unmount hook to a mounted element.** E.g. `span(onUnmountCallback(el => otherMountedDiv.amend(el)))`, then removing the span – via an inserter, or by unmounting its static parent. Should this work, or be refused? _Resolved: refused, because the span can't be mounted until it's done unmounting, and supporting this rare case isn't worth the complexity._ Airstream throws an error before anything changes in the DOM, so the span is unmounted and removed as usual (§3 "Refused placement"). The error interrupts the hook, unless it catches it. The same goes for moving it within its current parent, if that parent is mounted, and for moving an inserter from its content's unmount hook, if the inserter's parent is being unmounted. If the inserter is only replacing or removing that content, the move breaks the inserter, which is a known limitation: its sentinel is moved before its content refuses to move, so they end up in different parents. The same move works later, outside of the hook. Pinned in `LifecycleReentrancySpec`. Remaining limitation: if the hook moves the span to an _unmounted_ element, and then mounts that element right away, the span ends up in there, unmounted, until that element is mounted again.

---

## 12. Misc

### `contentMap` writes should be gated on DOM success

`contentMap` records _intent_ (§2), but a DOM operation can fail (an exception, e.g. `HierarchyRequestError`, turned into a reported error) or no-op (removing/replacing a node another host already stole). Recording a node the DOM rejected leaves a **phantom entry** — a node tracked but never in our span.

For the reconciling inserters (`children <--`, `child <--`, `text <--`) the map is rebuilt from the incoming list on every emission, so a phantom self-corrects on the next emission. `children.command <--` is different: it mutates its map incrementally and never rebuilds it, so a phantom would persist indefinitely (until `RemoveAll` / `ReplaceAll` / a foreign-type inserter takeover clears it).

**Resolution:** `ChildrenCommandInserter.updateList` keeps `contentMap` in step with what we actually own. Add-type ops (`Append` / `Prepend` / `Insert` / `ReplaceAll`) record a node only when its insert reports success, so a rejected node is never tracked. Removal is the mirror: `Remove` drops the node unconditionally (if it's not our content anymore, it isn't ours to track either), and `Replace` drops `oldNode` without a replacement only when it's no longer our content (`isOwnContent`, §3) — never when the DOM refused `newNode`, which would untrack a live node. **The reconciling inserters were left as-is, since they already self-heal**.

---

## 13. Quick-reference checklist for future changes

When touching inserter code, check the change against these:

1. Does it match the **plain-element analogy** (§1)? If a plain `div` wouldn't do it, an inserter probably shouldn't either.
2. Does it read the **DOM span** (sentinel-to-sentinel) for anything touching _live_ content, and use `contentMap` only as a lookup index (§2)?
3. Does it keep **moves seamless** (no re-mount) while an active parent exists, and only re-mount when there genuinely isn't one (§5, §6)?
4. Does it honour **last-write-wins** without failing on stale tracking (§4)?
5. Does it preserve the **`setNextInserterType` invariant** and sentinel bookkeeping (§7)?
6. Does it keep **innermost-slot-wins** and slot persistence (§9)?
7. Are new behaviours (especially teardown/swap **ordering**) pinned with `EventTracker` assertions and `#Note` comments per `notes/Testing.md`?
8. Does every node an inserter places get the inserter's **sentinel as its owner** (§2 "Ownership", §5)? Static placement uses the element.
9. Does it check whether each placement **succeeded** (`DomApi`'s and `addToDynamicList`'s results), and leave a refused item alone, without tracking it or moving the cursor past it (§3 "Refused placement")? Does anything that can be refused check first, before changing the owner (§5 "All or nothing")?
10. Does it keep the **kept-items contract** ([kept-items.md](kept-items.md)): no walk reaches a kept item while it's untracked, and its placement can't be refused? Otherwise it would be removed as an intruder ([intruders.md](intruders.md)).
