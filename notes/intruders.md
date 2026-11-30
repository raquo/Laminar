# Intruders: foreign nodes inside an inserter's span

An _intruder_ is a node that sits inside an inserter's span, but that the inserter doesn't track: something other than the inserter put it there, e.g. a browser extension, a page translator, a third-party script calling the DOM API directly, or your own code calling `DomApi` directly (see "Laminar nodes placed with `DomApi`" below). This document describes how Laminar treats intruders. For how Laminar treats external _removal_ of its own nodes, see [Inserters.md](Inserters.md) §3 "External mutation".

Terms:

- An _untracked node_ is any node that a walk over a span meets, that isn't one of the context's own tracked items (in `contentMap`, and still ours). When the walk meets it, it doesn't know yet whether it's inside our span.
- An _intruder_ is an untracked node that we know is inside our span, because our trailing sentinel is after it.
- An untracked node is not an intruder if we can't tell that it's inside our span:
  - In a span without a trailing sentinel (`child <--`, `text <--` in a static spot), the first untracked node is where our span ends. It could be the next static child of the element, another inserter's content, or a foreign node inserted right after our content – we can't tell them apart. This includes our former content that another inserter placed again in the same spot, e.g. with `amend`: it's still in `contentMap`, but not ours anymore.
  - If our trailing sentinel is misplaced, the nodes after our content (see "A misplaced trailing sentinel" below).
- Kept items are the one case where Laminar deliberately leaves untracked nodes inside a span, so they would count as intruders. They're not treated as such only because the walk that keeps them checks `keepItem` first, and no other walk reaches them before they're placed – see [kept-items.md](kept-items.md).

Public messages say "untracked node" (e.g. `DomError.UntrackedNode`), since "intruder" can sound like a security issue.

## Which spans can detect intruders

Only spans with a trailing sentinel can tell an intruder apart: `children <--`, `children.command <--`, and any dynamic inserter rendered as a `children <--` list item (its group gets a sticky trailing sentinel). Everything between the leading and the trailing sentinel is our content, so a node there that isn't in the context's `contentMap` (and isn't inside a nested item's span, which the walks step over via `lastNode`) is an intruder.

`child <--` and `text <--` in a static spot have no trailing sentinel. Their span ends at the first node that isn't theirs, and that node could just as well be a legitimate next sibling, e.g. the next static child of the element. So these inserters can't detect intruders: they stop at the first unknown node, silently.

## The rule: treat intruders like an element's foreign children

We follow the plain-element analogy ([Inserters.md](Inserters.md) §1). If third-party code puts a foreign node inside a plain `div` that Laminar manages, the foreign node stays in the `div` while the `div` lives, moves with the `div` wherever it goes (including into a slot), and is removed from the document with the `div`. The span of an inserter behaves the same way:

| What happens to the span | What happens to its intruders |
|---|---|
| `children <--` update (the list stays) | Reported, and left in place, wherever they are in the span, on every update. |
| A list item's `child <--` / `child.maybe <--` / `text <--` / `text.maybe <--` emission that replaces the item's node or updates its text, including a re-emission of the same node, and `child.maybe <--` emitting `None` (it renders an empty comment node) | Left in place, like an element's foreign children when one of its own children is replaced. Not reported. |
| The span's content is removed: a nested group is removed from its list, `children.command <--` `RemoveAll` / `ReplaceAll`, a list item's `text.maybe <--` emission to `None`, a list item's first emission after a remount or after `text.maybe <--` emitted `None` (it takes over the span), or another inserter type takes over the spot (`removeContentMapNodesFromDom`) | Reported, and removed from the DOM along with our content. |
| A nested group moves, within the same parent (`NestedGroup.moveTo`) or to another parent (`NestedGroup.moveToParent`) | Moved along with the group, in their positions. Not reported. They follow the group's slot (see below). |
| Walks that don't change the DOM: taking over content (`adoptContentOf`), parking `onMountInsert` content | Ignored. The intruder stays in our span. |
| `children.command <--` `Insert(node, atIndex)` | Counted as positions in the span, like an element's foreign children count for an index into the element. |

Third parties that insert their nodes into random places of a Laminar-managed DOM must be ready for those nodes to be removed: Laminar could just as well have removed their parent element, to much the same effect.

### Laminar nodes placed with `DomApi`

If your code puts a Laminar node into a span with `DomApi` (e.g. `DomApi.insertChildBefore`), it's not one of the inserter's tracked items, so it's an intruder too. Laminar handles intruders as raw DOM nodes, without looking for the Laminar node behind them:

- Removing it, when the span's content is removed, only detaches its DOM node. It's not unmounted: its subscriptions stay alive in the owner you passed to `DomApi`, until that owner unmounts. If that owner is long-lived, e.g. the list's parent element, this leaks for as long as it lives.
- Moving it to another parent with its group is a raw DOM move, so Laminar's record of the node's parent still names the old parent.

So code that does this must remove or move the node itself, with `DomApi`, before Laminar removes or moves the span's content, or pick an owner whose lifetime matches the span's.

v17 handled this worse. The `children <--` diff threw `prevChildFromRef[children]: not found` when its removal loops met any untracked node. Teardown (`removeOldChildNodesFromDOM`) stopped at the first untracked node, leaving it, and every tracked item after it, in the DOM and mounted.

## Reporting intruders

Laminar doesn't report intruders by default: page translators and browser extensions create them in production, outside of the app's control, so reports would mostly be noise. To get them, register a callback:

```scala
DomApi.untrackedNodeAlerts.register(intruder => ...)
DomApi.untrackedNodeAlerts.unregister(sameFunctionValue)
```

The callback gets the intruder node (an element, or e.g. a text node) while it's still in its place, before Laminar removes it (if it does): `intruder.parentNode` is the inserter's parent element. A callback may remove the intruder itself, but must not otherwise change the DOM: Laminar is in the middle of walking the inserter's span. Callbacks are called in registration order. This follows Airstream's unhandled error callbacks, and uses the same mechanism (Airstream's `CallbackRegistry`): if a callback throws, its error is rethrown asynchronously, and the other callbacks still run.

Laminar provides `DomApi.untrackedNodeDomErrorCallback`, which reports each intruder as a `DomError` of kind `UntrackedNode` to Airstream's unhandled errors (if `DomApi.shouldReportDomErrors`). Anything else – filtering out a page translator's `<font>` wrappers, reporting each intruder only once (e.g. with a `js.WeakSet`), sending reports to your error tracker – is up to your callback.

The same intruder is reported on every `children <--` update while it stays in the span, so a callback that reports to an error tracker should probably deduplicate.

Laminar's own test suite registers a collecting callback for every test, and fails a test that produces intruder reports it doesn't intercept with `withCollectedIntruders` (see [Testing.md](Testing.md)).

### Common sources of intruders

- Page translators (e.g. Chrome's built-in Google Translate) replace text nodes with `<font>` elements that hold the translation. This only creates intruders for text nodes that sit directly in a span, e.g. `text <--` as a `children <--` item, or strings rendered by `children <--`. Text inside elements is translated inside the element. Mark such content with `translate := false`, or wrap text in elements, to avoid this. Note that a translated text node is also removed from the DOM, so Laminar's later updates to it aren't visible.
- Browser extensions that inject UI next to form fields (grammar checkers, password managers) may insert elements next to an input or a textarea, which creates an intruder if that field is an item of a list.
- A/B testing and personalization scripts that rewrite the page.

## Slots

When a group's slot changes as it moves – into a slot, out of it, or between two slots – an element intruder follows it, but only if its `slot` attribute matches the group's previous slot (no `slot` attribute counts as matching no slot). An intruder whose slot is different keeps it: something else gave it that slot on purpose, so that write wins. When the group's slot doesn't change, we don't touch intruders' slots at all. Unlike our own content, whose slot we re-apply for last-write-wins, re-applying an intruder's slot would fight its author on every update. Text nodes can't be slotted, so they end up in the default slot of a web component.

This happens only when we move the group (`NestedGroup.applySlotToIntruder`, from `moveToParent` and `applySlot`). On a `children <--` update that doesn't move the group, we don't change intruders' slots: we only find intruders long after they were inserted, so changing their slot then would be arbitrary.

## A misplaced trailing sentinel

Everything above relies on the trailing sentinel marking the end of our content. If something outside of Laminar removes it, or moves it elsewhere, the nodes after our content would look like intruders, and a teardown would remove them, or a move would take them along – including other inserters' content and static elements.

So when a walk over our span meets an untracked node, it checks that the trailing sentinel is still after that node, in our parent. If it isn't, Laminar reports a `DomError` of kind `MisplacedSentinel` (if `DomApi.shouldReportDomErrors`), and stops treating untracked nodes as intruders: it leaves them alone, and doesn't report them. Walks that remove, move or list our content (`removeContentMapNodesFromDom`, `forEachContentInDom`) still look for the rest of our tracked items, up to the trailing sentinel or the end of the parent. Past that point they only count a tracked item as ours if our sentinel still owns it (`InsertContext.contentMapItem` with `checkOwnership`), like spans without a trailing sentinel do, so they leave other inserters' content alone. The `children <--` diff keeps removing its remaining old items, as it always did, and reports a misplaced sentinel once for each untracked node it meets. The check only runs at untracked nodes, so spans without intruders don't pay for it. When a group with a missing trailing sentinel moves to another parent, it puts its trailing sentinel back after its content.

This doesn't cover every case: a trailing sentinel moved further down the same parent, past other nodes, can't be told apart from intruders before it. And `NestedGroup.moveTo` within the same parent moves the nodes up to the trailing sentinel without this check.

## Where intruders are handled

- `ChildrenInserter.updateChildren`: `removeOrSkipItemAtCursor` steps over an untracked node at the cursor, and reports it if it's an intruder. After all items are placed, the diff removes the remaining old items. Then, while the trailing sentinel is still ahead, it keeps walking up to the trailing sentinel to report intruders. Normally, the cursor is at the trailing sentinel by then.
- `InsertContext.removeContentMapNodesFromDom`: reports and removes intruders, unless `keepItem` matches them (then they're left in place, like any kept item).
- `InsertContext.forEachContentInDom` walks our tracked items and intruders, in DOM order. `NestedGroup.applySlot` re-slots both. `NestedGroup.moveToParent` moves both (tracked items with `addToDynamicList`, intruders with a raw DOM move), based on a `currentContentFromDom` snapshot. `currentContentInsertersFromDom` lists only the tracked items.
- `NestedGroup.moveTo` moves the raw DOM nodes from the leading sentinel to `lastNode` when staying in the same parent, which includes intruders.
- `InsertContext.checkTrailingSentinelIsAfter`: the misplaced trailing sentinel check, which the walks call at each untracked node they meet (until it fails). `InsertContext` and `ChildrenInserter.updateChildren` wrap it in a same-named helper that returns `false` when there's no trailing sentinel.
- `DomTree`: the intruder callbacks.

The cost when there are no intruders: one end-of-content check per `children <--` update, at the end of the diff. Nothing else changes in the walks until they meet an untracked node. Each intruder costs one `compareDocumentPosition` per walk that meets it (in the `children <--` diff, two for intruders after the last item), one DOM move per cross-parent move, one DOM removal when it's removed, and a call to each registered callback when it's reported.

## No false positives from normal Laminar usage

An intruder report means a node in a trailing-sentinel span that's not in that context's `contentMap`. Normal Laminar usage (without calling `DomApi` directly) never leaves a Laminar node there:

- Static placement (`amend`, element modifiers) appends at the end of the parent, past our trailing sentinel.
- An inserter stealing a node moves it into its own span, which is outside of ours. If the thief is nested in our list, our walks step over its whole span.
- Moving an item between two lists in one transaction either steals it or removes and re-mounts it (issue #163, see [Inserters.md](Inserters.md) §10), but never leaves it untracked in a span.
- Lifecycle hooks that emit to a bus or set a Var during an update don't interleave with it: Airstream runs their update in a new transaction, after the current one.
- Kept items are the one case where Laminar deliberately leaves an untracked node in a span. Their contract makes sure that no walk sees them as intruders – see [kept-items.md](kept-items.md). Teardown removes intruders, so a kept item mistaken for an intruder would be removed from the DOM without unmounting, which makes this contract important.

This was checked by instrumenting the whole test suite (only `InserterExternalMutationSpec`, which inserts intruders on purpose, left untracked nodes in a span), and by targeted probes (moves between lists in one transaction in both orders, moves into and out of nested groups, `children.command <--` stealing, inserter type switches, hooks that `amend` the list's parent during an update).

## Tests

- `InserterIntruderSpec`: moves (within and across parents, with a `REFERENCE` plain-element test), slots, removal, a misplaced trailing sentinel, interactions with kept items, emissions of single-child list items (`child <--`, `child.maybe <--`, `text <--`, `text.maybe <--`), remounts, and a check that inserters never compare DOM positions without intruders.
- `IntruderCallbackSpec`: the callbacks: off by default, order, timing, unregistering (also from inside a callback), `untrackedNodeDomErrorCallback`, filtering, removing the intruder.
- `InserterExternalMutationSpec`: `children <--` updates around intruders at the head, middle and tail of the span, `children.command <--` and takeover teardown, and `child <--`, which can't detect intruders.
