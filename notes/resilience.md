# Limits of Laminar's resilience to bad instructions

Laminar tries to recover from programmer errors: an invalid DOM operation is reported (usually as a `DomError` sent to Airstream's unhandled errors), and Laminar stays consistent, like the DOM does when it refuses an operation. But we don't promise full resilience. Some bad instructions can leave things in a broken state, because handling them would cost too much on the paths that correct programs use, or because no outcome would be fully correct.

This document collects such cases, so that we know where the limits are. These are known limitations, not bugs. **The list is not comprehensive.**

## Moving an element into something inside it, while that thing is inactive

Moving an element into its own descendant is always invalid, and the DOM refuses it. Usually, Laminar reports the error and nothing changes. But if the element is mounted, and the place it's moved into is not mounted yet, the element ends up unmounted for good: it stays on the page, but its subscriptions and mount hooks are dead.

Why: Laminar unmounts an element _before_ moving it, so that its unmount hooks run while it's still in the document (`ReactiveChildNode.willSetParent`). A mounted element moved into an unmounted parent counts as unmounting, so it unmounts, and hands its lifecycle to the new parent. Then the DOM refuses the move. The element stays where it was, but its lifecycle now follows something inside itself, so it never mounts again. Checking first would cost extra on every unmounting move (see "Layer 1" in [ISSUES-C-refused-placement.md](../ISSUES-C-refused-placement.md)), to protect against code that's wrong anyway.

This only happens through static placement (`amend`, `DomApi`). Inserters place content only while they're mounted, so they never hit it. Two ways to get there:

### During mount, into a child that hasn't mounted yet

```scala
val y = div("y")
lazy val x: Div = div(
  "x",
  onMountCallback { _ =>
    y.amend(x) // x into its own child
  },
  y
)

render(container, x)
```

When `x` mounts, its modifiers activate in order, and the callback comes before `y`, so `y` isn't mounted yet when the callback runs. The DOM refuses the move with a `HierarchyRequestError`, but `x` was already unmounted. Airstream then also fails with "Can not activate DynamicOwner: it is already active", and `x` and `y` never mount or unmount again.

A realistic version is a mount callback that calls a helper like `moveInto(target, el)`, where `target` happens to be (or be inside) one of `el`'s descendants.

### Into `onMountInsert` content that's waiting for a web component

`onMountInsert` on a web component whose readiness is async (e.g. Shoelace or Lit components, or a lazily loaded definition) parks its previous content when the element remounts: the content stays in the DOM, but doesn't mount until the component is ready (see [Inserters.md](Inserters.md) §7, "Async readiness").

```scala
val inner = div("inner")
val card = sl.Card(onMountInsert(_ => inner))
val wrapper = div(card)

// wrapper is mounted, unmounted, then mounted again.
// card isn't ready yet, so inner is parked: in the DOM, but not mounted.
// While waiting:
inner.amend(wrapper) // wrapper contains card, which contains inner
```

The DOM refuses the move, but `wrapper` was already unmounted, along with everything inside it. It stays on the page, unmounted for good, and `inner` doesn't mount when `card` becomes ready either.

## Moving an inserter into something inside it, while that thing is waiting for a web component

Moving a dynamic inserter (e.g. a `children <--` list) into its own content is invalid, like moving an element into its own descendant. Laminar refuses it (`NestedGroup.moveTo`), by walking up the chain of owners of the place it's moved into. That chain doesn't reach past parked `onMountInsert` content (see above): parked content is owned by a placeholder that's never placed anywhere, so the walk ends there, and the move isn't refused.

```scala
val inner = div("inner")
val card = sl.Card(onMountInsert(_ => inner))
val wrapper = div(card)
val list = children <-- Val(List(wrapper))
val outer = div(list)

// outer is mounted, unmounted, then mounted again, so inner is parked.
// While waiting:
inner.amend(list) // list renders wrapper, which contains card, which contains inner
```

The list's markers move into `inner`, but the DOM refuses to move `wrapper` there, so the list is left split. `wrapper` stays in `outer`, unmounted for good.

## A refused element can still get its new slot

When Laminar places an element with a slot (`Slot(name)(...)`), it sets the element's `slot` attribute _before_ the DOM operation. If the DOM refuses the operation (e.g. the element would be moved into its own descendant), the element stays where it was, but keeps the new `slot` attribute. If it's in a web component, it moves to that slot there.

```scala
val inner = div("inner")
val panel = div(inner)
val button = sl.Button(panel) // panel is in button's default slot

inner.amend(new Slot("prefix")(panel)) // panel into its own child
```

The DOM refuses the move with a `HierarchyRequestError`, and `panel` stays in `button`, but now in its `prefix` slot. Nothing is unmounted. This applies to static placement and to the inserters alike, since they share the insert methods (`DomTree.appendChild`, `insertChildBefore`, `insertChildAfter`). `DomTree.replaceChild` (used by `child <--`) checks first, and applies the slot only after that, so it doesn't have this issue.

## A refused node can leave `child <--` or `onMountInsert` empty

When `child <--` replaces a node that it showed and still owns, it uses `DomTree.replaceChild`, which checks first: if the DOM would refuse the new node, the old one stays, mounted, like with a plain element. In every other case, `child <--` and `onMountInsert` remove their previous content first, and only then place the new node. If that placement is refused (the new node is the parent element or contains it, or a dynamic inserter would move into its own content), the error is reported, and the spot is left empty. The next emission or mount renders normally.

```scala
var mounts = 0
val a = span("a")
lazy val el: Div = div(
  onMountInsert { _ =>
    mounts += 1
    if (mounts == 1) a else el // el into itself on the second mount
  }
)

// el is mounted, unmounted, then mounted again.
```

On the second mount, `a` is removed, then the DOM refuses to put `el` into itself. `el` stays empty.

Why we don't check first: the "remove first" path runs when there's no last seen node of our own to replace, so the content it removes usually comes from a previous mount or a previous inserter. Keeping that content after a refusal would mount it again, with the logic that `fn` (or the new emission) was meant to replace, e.g. `onMountInsert` content parked while waiting for a web component, which may use the previous mount's dead owner.

## Nodes inserted into an inserter's span by external code

Third-party code (browser extensions, Google Translate, scripts using the DOM API directly) can insert nodes inside an inserter's span. Laminar treats these _intruders_ like foreign children of a plain element: it moves them along with their span, and removes them when the span's content is removed. So their authors must be ready for those nodes to be removed from the DOM. Laminar doesn't report intruders unless you register an intruder callback (`DomApi.untrackedNodeAlerts`). If external code moves or removes an inserter's trailing sentinel, Laminar can only partly detect that: it reports a `MisplacedSentinel` error, and stops treating the nodes after the inserter's content as intruders, but some cases go unnoticed. Inserters without a trailing sentinel (`child <--`, `text <--` in a static spot) can't tell intruders from their next sibling, so they ignore them. See [intruders.md](intruders.md).
