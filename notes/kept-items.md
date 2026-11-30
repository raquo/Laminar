# Kept items: reusing content out of a teardown

A _kept item_ is an item inside content that's being torn down, that the caller's next state still uses. Rather than unmounting it and mounting it again, the teardown leaves it in the DOM where it is, and the caller then moves it into its new place, without re-mounting it. Like moving a plain element out of a wrapper that's being removed, within the same parent.

## How it works

`InsertContext.removeContentMapNodesFromDom` takes a `keepItem` predicate, and passes it down through `removeFromDynamicList` → `NestedGroup.removeFromParent` into every nested item it tears down. The predicate is called with each item's `stableFirstNode` – its identity, the same key as in `contentMap` – not with an inserter object, because the same item can be represented by different inserter objects over time (e.g. fresh `SlottableChildInserter` wrappers on every emission).

A kept item – a plain node, or a nested dynamic inserter with its whole span and live subscription – is handled in three steps:

1. The walk doesn't remove it. If the walking context tracks it, the walk first transfers it to `newKeptItemOwner` (usually the caller's own sentinel, where the caller will place it).
2. The ownership changes first because the item may be inside a nested group that's being torn down, and removing that group's sentinel would unmount everything that the sentinel owns. After the transfer, the item follows the caller's lifecycle (`InserterOwnershipSpec` "a node kept from … follows the list's lifecycle afterwards").
3. When the walk is done, the item is still in the DOM where it was, but no context's `contentMap` tracks it. The caller must promptly place it where it belongs, and track it there.

## Callers

| Caller | What it keeps | When the item is tracked again |
|---|---|---|
| `children <--` update (`ChildrenInserter.updateChildren`), removing an old item that's not in the new list (`keepNestedItem = nextInsertersMap.has`) | Items nested inside the removed item that the new list still has (`InserterMoveSpec` §4e) | When the diff reaches the item, and moves it into place |
| `child <--` switching to a node, while clearing other content (`removeAllContent(keepItem = newChildNode)`), e.g. taking over a span that contains its new node, even nested ([Inserters.md](Inserters.md) §7) | The new node, if it's somewhere in the old content | Right away: `removeAllContent` adds it to `contentMap` before placing it |
| A dynamic inserter rendered into a spot (`DynamicInserter.renderOnMount`, `keepItem = this`) | Its own group, if the spot's old content contains it | Right away, as above, then `moveTo` places it |
| `children.command <--` `ReplaceAll(newNodes, minimizeDiff = true)` (`keepItem = newNodeRefs.has`) | Old nodes that are also in `newNodes`. Those that are already in the right place aren't moved. | In the placement loop, right after the teardown |
| `NestedGroup.removeFromParent` | Passes the caller's `keepItem` down to its own content | Whenever the original caller places the item |

With `minimizeDiff = false`, `ReplaceAll` skips this work for performance: it removes all current nodes, then appends `newNodes`, re-mounting any overlap.

## The contract, and why it holds

Kept items are the one case where Laminar deliberately leaves an untracked node inside a span. In a span with a trailing sentinel, an untracked node is an intruder, which teardown removes from the DOM, without unmounting it (see [intruders.md](intruders.md)). So a kept item must never be seen by a walk as an intruder. If it were, it would be removed from the DOM while still mounted, with live subscriptions: a leak, and a broken item. The following conditions make sure that this can't happen. Nothing checks them at runtime, so changes to the inserters must preserve them.

### 1. No walk reaches a kept item while it's untracked

Between the teardown and the placement, the item is untracked. That's safe only because no other walk of its span happens during that time:

- The walk that keeps the item checks `keepItem` _before_ it treats a node as an intruder. That order matters for untracked nodes that `keepItem` matches.
- The `children <--` diff leaves kept items behind its cursor: `removeOrSkipItemAtCursor` captures the removed item's `lastNode.nextSibling` before removing it, and continues from there, so it never steps onto the kept items left in its span. Every kept item is in the new list, so the diff places it on its turn, in the same update.
- The other callers place their kept items in the same synchronous call as the teardown.
- User code does run during that time: unmount hooks of the items that are being torn down. But anything reactive that they trigger (emitting to a bus, setting a Var) runs in a new Airstream transaction, after the current update. Static placement (`amend`) only appends at the end of the parent, past the trailing sentinel, and doesn't walk any span.

### 2. Placing a kept item is never refused

If a placement were refused ([Inserters.md](Inserters.md) §3 "Refused placement"), the item would be stranded: mounted, in the DOM, owned by the caller's sentinel, but tracked by nobody. The next teardown of that span would remove it as an intruder. Refusal is impossible today because of where the item is: a node inside our span can't be an ancestor of our parent element, and a kept group can't contain the list that it's moving into, since that list's span contains the group.

### 3. A kept item whose turn already passed is not inside the removed item

The `children <--` diff keeps every item that's anywhere in the new list. Could an item whose turn in the new list has already passed be kept by a later teardown, and stranded behind the cursor, where nothing will place it? No:

- At its turn, the item wasn't in the list's own `contentMap` (it was nested, not ours), so the diff placed it as a new item, which took it out of the nested group. By the time that group is torn down, the item is no longer inside it.
- If that placement was refused, the diff deleted the item from `nextInsertersMap`, so it's not kept, and it's torn down with its group.

### 4. Two placement orders

The single-node callers (`child <--`, `renderOnMount`) track the kept item before placing it. If that placement were refused, `contentMap` would have a phantom entry (tracked, but not in our span), which is harmless, because those inserters rebuild their `contentMap` on every emission. The other callers place first, and track afterwards, so a refusal there would strand the item (see 2).

## Tests

`InserterIntruderSpec` pins the interaction between kept items and intruders: a kept item whose turn comes after its group's teardown, and one whose turn comes before it, a kept item from a doubly-nested group, an unmount hook that updates the list during a teardown with kept items, `children.command <--` `ReplaceAll(minimizeDiff = true)`, and `child <--` taking over a `children <--` span. Each test also checks that a later update is clean, which would catch a stranded kept item. Other kept-item tests: `InserterMoveSpec` §4e, `InserterTakeoverSpec`, `InserterOwnershipSpec`.
