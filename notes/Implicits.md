# Implicits: Laminar's conversions and typeclasses, and Scala 2 vs 3 resolution

How Laminar's implicit conversions and typeclass instances are laid out and why, plus general findings about implicit resolution in Scala 2.13 and 3, so that the next implicits problem doesn't start from scratch. Most of this came from making `scala.Array` and other invariant collections work everywhere Laminar accepts a `Seq`, from reviewing how `Option` is treated as a collection, and from designing `child.maybe <--` / `text.maybe <--` support for `Option`, `js.UndefOr` and custom optional types.

**Evidence labels** used throughout:

- **Confirmed**: reproduced by compiling / running code, the outcome is a fact.
- **Inferred**: an explanation consistent with all experiments, but the compiler internals were not checked.
- **Speculation**: a plausible guess with weak or no direct evidence.
- **Unexplained**: observed, but no explanation found.

"v17" means Laminar v17.2.1. "master" means `fc76a3c7`, the last commit before the array work. Some early checks used master as a stand-in for v17, because its `seqToSetter` / `seqToModifier` / `componentSeqToInserter` have v17's shapes. Later probes (§4, §5.2) ran against the actual `v17.2.1` tag.

**Always check implicits changes on Scala 2.13 too.** Most problems below were 2.13-only (§6, §9).

## Design goals and the author's preferences

These come from the author, and every design in this file is judged against them. When a trade-off between them comes up, the author decides; don't settle it by picking a design.

- **No regressions vs v17.2 in what users write**, especially mixed-type and conversion cases. For example, `child <-- stream.map { case 0 => "text"; case _ => div() }`, `Some(new Foo)` with the user's own `implicit def fooToDiv`, and `Some(div())` / `Some("text")` in one inline source (§4.5, §7.10).
- **Choosing a design is not accepting its losses.** Never remove, weaken or re-label tests or compile-matrix rows to make a design pass. Report the losses, and keep them visible until the author explicitly accepts them. The author may accept a small edge-case regression if the benefits are worth it, but that's the author's call.
- **One typeclass per kind of collection, and they work everywhere.** `RenderableSeq` for sequences, `RenderableOpt` for optional values. `RenderableOpt` should work like `RenderableSeq`: `Option`, `js.UndefOr` and users' own optional types work in static contexts, `child.maybe <--` and `text.maybe <--`, with no extra conversions or imports. `children <--` rejects optional types on purpose (§4.3). Users should extend Laminar with typeclass instances, not their own conversions (§5.1).
- **Simplicity, in implicits and in general.** As few conversions, priority levels and helper types as possible. No types that mean nothing to users and that would leak into their error messages, e.g. a `MaybeNode` type alias. `MaybeChild` is such a type too: it exists only because no better way to support inline optional values in `child.maybe <--` was found (§4.5, §7.13). Removing it is still a goal.
- **No overloads of user-facing methods** where avoidable: they hurt error messages (§6.5) and break per-value conversions (§7.11). `child <--` / `child.maybe <--` still have a member method plus a generic extension method, only because no way to keep per-value conversions without that pair was found (§7.10). Removing it is still a goal.
- **No platform-specific (`scala-2.13` / `scala-3`) code** if avoidable. New features may be Scala 3-only if that's what it takes. Scala 2.13 support for `|` types (e.g. inline `js.UndefOr` in `child.maybe <--`) isn't required, though it works now.
- **Efficiency:** no intermediate observables in receivers; pass typeclass instances down to the inserters instead. Avoid per-event allocations on hot paths (§2).
- **Good error messages** for wrong types: they should point users to the fix (`@implicitNotFound` messages, §1 rules).
- **Polish, not constraints:** rejecting plain elements in `child.maybe <--` on Scala 3, and `text.maybe <-- EventStream.empty`. Nice to have, but not worth complexity or regressions. Both work now.
- **Fallback the author would have settled for:** `RenderableOpt` covering only `Option` and `js.UndefOr`, without users' own types, if that were much simpler. It wasn't (§8.5).


## 1. Layout of `Implicits.scala`

`src/main/scala/com/raquo/laminar/api/Implicits.scala` has four priority levels (§7.1), highest first:

| Trait | Conversions |
|---|---|
| `Implicits` | v17's exact `seqToSetter(Collection[Setter[El]])` (+ unrelated syntax implicits) |
| `Implicits.LowPriorityImplicits` | `setterSubtypeSeqToSetter[Collection[_], S <: Setter[El], El]` |
| `Implicits.LowerPriorityImplicits` | `textToTextNode`, `componentToNode`, `seqToModifier` |
| `Implicits.LowestPriorityImplicits` | `componentToInserter`, `componentSeqToInserter` |

Why each conversion is where it is:

- **Exact `seqToSetter` above `setterSubtypeSeqToSetter`:** in Scala 2 the two are ambiguous for collections whose element type is exactly `Setter[X]`, e.g. `List(cls("a"), title("t"))` (§7.6). Priority resolves that.
- **Exact `seqToSetter` must exist at all:** Scala 2 needs it to pick an `Array.apply` overload for inline `Array(...)` literals of non-setters, e.g. `div(Array("a", "b"))` (§6.7).
- **`setterSubtypeSeqToSetter` in its own trait, above `seqToModifier`:** it's more specific than `seqToModifier`, so it would only tie with it from a lower trait (§7.2). In the same trait, scalac picks it by specificity, but IntelliJ reports the two as ambiguous (false errors in the editor). One trait higher, it wins on both priority and specificity, so neither has a choice to make. It can't join `seqToSetter` in `Implicits` either (§7.6). It makes invariant collections of one setter type (e.g. `Array[CompositeKeySetter[...]]`) usable where a `Setter` is required.
- **`textToTextNode` / `componentToNode` with `seqToModifier`:** for a collection that also has its own `RenderableText` / `RenderableNode`, `seqToModifier` must win on specificity, as in v17. In a higher trait they'd be ambiguous with it (§5.2).
- **Inserters lowest:** they're only for contexts that require an `Inserter` (`onMountInsert`, Web Component slots), and are more expensive than plain modifiers. They need their own trait: moving them to `object Inserter` breaks Scala 2 (§8.4).

Rules, all following from §6 and §7:

- Put cheap, discriminating params (`RenderableCollection`, `RenderableNode`, `RenderableText`, …) first, and conversion-typed params (`A => X`) last (§6.3).
- Generic fallback typeclass instances belong in the typeclass's companion object, not in an imported implicits trait (§7.7). Exception: the built-in `CompositeValueMapper` instances live in the imported `CompositeValueMapper.Implicits`, so e.g. a user's mapper in the companion of their own `Seq[String]` subtype would be shadowed by `StringSeqValueMapper` (Inferred, niche, §10).
- Typeclasses that users may need to implement have `@implicitNotFound` messages that say how: `RenderableCollection`, `RenderableSeq`, `RenderableOpt`, `RenderableNode`, `RenderableText`, `RenderableInserter`.
- Laminar's wildcard imports (`import com.raquo.laminar.api._`, `import com.raquo.laminar.api.L._`) may not be compatible with additional imports of the same implicits by name, e.g. `import com.raquo.laminar.api.L.textToTextNode` in an enclosing scope. In Scala 2, the two imports can make the name ambiguous, which silently disables that implicit, and other conversions then fail in confusing ways (§6.8). Keep this in mind for tests, docs examples, and user reports of 2.13-only errors.
- Avoid overloading `<--` (and similar user-facing methods). Overloads add noise to compiler error messages for wrong types (§6.5), and kill expected-type propagation (§7.11). Prefer one generic method with typeclass params, and handle special cases through the typeclasses. `child <--` / `child.maybe <--` use a member method plus a generic extension method, which isn't technically an overload, but is a similar compromise: it's only there because no single method keeps per-value conversions (§7.10).

**Which conversion wins is observable at runtime (Confirmed).** `val m: Modifier[Div] = List(cls("a"), href("b"))` is a `Setter` at runtime when a setter conversion wins, and a plain `Modifier` when `seqToModifier` wins. The static type is always the expected type, so users can only observe this with runtime type tests (`case s: Setter[_]`). Nothing in Laminar's `src/main` does such type tests on setters. The author's intent: collections of setters should combine into a `Setter`.

| Modifier expected, collection of setters | v17 / master | Now |
|---|---|---|
| `List` / `Array` of mixed setter types (element type exactly `Setter[X]`) | `Setter` | `Setter` |
| `List` of one setter type (covariant) | `Setter` | `Setter` |
| `Array` / `js.Array` / … of one setter type (invariant) | `Modifier` | `Setter` |

**Users' own collection conversions** (conversion param first, §6.3) compile under both import styles on both Scala versions. v17 diverged on 2.13. **Hazard (2.13):** a named import of a Laminar conversion (e.g. `import com.raquo.laminar.api.L.textToTextNode`) in an outer scope, plus a wildcard `import api._` in an inner one, disables that conversion as an implicit (§6.8).

**Source / binary compatibility vs v17:** `seqToModifier`'s implicit params swapped order, `textToTextNode`, `componentToNode`, `seqToModifier` moved to `Implicits.LowerPriorityImplicits`, and the inserter conversions to `Implicits.LowestPriorityImplicits`. This only breaks code that names these conversions through the traits, or passes implicit args by hand. Fine for 18.0.0.

**Tests** guarding all of this, cross-compiled unless noted:

- `ArrayCollectionsSpec`: all array contexts, incl. inline `Array(...)` literals (also nested and mixed with binders), mixed setter types, runtime `Setter` checks (and that collections of non-setters stay plain modifiers), composite keys (§3), and one test per invariant collection type (`scala.Array`, `js.Array`, `ew.JsArray`, `ew.JsVector`) through a shared helper, so that this isn't seen as a `scala.Array`-only issue.
- `ApiImportCollectionsSpec`: the same basics under `import com.raquo.laminar.api._` (§6.6).
- `UserCollectionConversionSpec`: users' own conversions under both import styles (§6.3), whole-collection `RenderableNode` / `RenderableText` instances (§5.2), and a user's `RenderableText[Option[Int]]` (§4.4).
- `OptionCollectionsSpec`: `Option`, `js.UndefOr` and a custom `RenderableOpt` type: as collections (static children, setters incl. runtime `Setter` type, `onMountInsert`), in `child.maybe <--` / `text.maybe <--` (inline and typed sources, several optional types in one source, `TextNode`-s inserted as is, no re-mount when the same element is re-emitted), and that `children <--` rejects them (§4).
- `RenderableSpec`: `child <--` / `child.maybe <--` with text values, mixed-type inline sources, users' own conversions to elements (incl. inside `Some` / `js.defined`), and rejecting values without `RenderableNode` / `RenderableText` (§4.5).
- `ReceiverCompileSpec`: compile-only, one test per case of the receiver compile matrix (§8.5) that should compile on both versions, plus `assertTypeError`s for the cases that must be rejected. Cases whose result differs between Scala versions, or that are only nice to have, live only in the matrix.


## 2. Collections: `RenderableCollection`, `RenderableSeq`, `RenderableOpt`

Every Laminar API that accepts a collection is generic in `Collection[_]` and takes an implicit typeclass instance for it:

- `RenderableCollection[-Collection[_]]` (`src/main/scala/com/raquo/laminar/modifiers/RenderableCollection.scala`): required by static contexts. Has `toSeq` and `foreach`.
- `RenderableSeq[-Collection[_]] extends RenderableCollection[Collection]`, with no extra methods: required by `children <--` only. It marks collections that are sequences of children, as opposed to `Option` / `js.UndefOr` (§4.3).
- `RenderableOpt[-Opt[_]] extends RenderableCollection[Opt]`, adding `toJsUndefOr` (the only abstract method) and `fold`: required by `child.maybe <--` / `text.maybe <--` (§4.5). `toSeq`, `fold` and `foreach` have default implementations based on `toJsUndefOr` and `js.UndefOr`'s `@inline` ops, so an instance (built-in or user's) only implements `toJsUndefOr`. Neither built-in instance allocates in it. A value that is itself `undefined` (e.g. `Some(())`) counts as empty; no renderable value is `undefined`, so this doesn't change rendering (Inferred). There's no `toOption`: it would allocate a `Some` for `js.UndefOr`. A call through the virtual `fold` probably still allocates its two closure arguments at the call site (Inferred: not measured).

Built-in instances, all in `object RenderableCollection` (§7.8):

- `RenderableSeq`: `collection.Seq`, `scala.Array`, `js.Array`, `ew.JsArray`, `ew.JsVector`, `laminar.Seq`.
- `RenderableOpt`: `Option`, `js.UndefOr` (§4).

All are contravariant, so the `collection.Seq` instance also serves `List`, `Vector`, etc.

| Feature | Code | Requires | Uses |
|---|---|---|---|
| `div(collection)` | `seqToModifier` | `RenderableCollection` | `foreach` |
| `val s: Setter[Div] = collection` | `seqToSetter`, `setterSubtypeSeqToSetter` | `RenderableCollection` | `foreach` |
| `onMountInsert`, slots | `componentSeqToInserter` → `SlottableChildrenInserter` | `RenderableCollection` | `toSeq` |
| `children <-- ...` | `ChildrenInserter` | `RenderableSeq` | `toSeq` |
| `child.maybe <--`, `text.maybe <--` | `MaybeChild` conversions, extension methods (§4.5) | `RenderableOpt` | `toJsUndefOr` |

**Efficiency: pass typeclasses down, don't `map` the source.** Receivers pass their typeclass instances (`RenderableSeq`, `RenderableOpt`, `RenderableNode`, `RenderableText`) into the inserter, which applies them to each event. They don't convert values with `source.map(...)` first. Each such `map` creates an intermediate observable: an extra propagation step, its own observers list, and, for signals, its own stored current value, with a `Try` allocated per event. Where the inserter only takes a `RenderableNode`, the receiver builds one per `<--` call instead, e.g. `child.maybe <--` builds a `RenderableNode[Opt[C]]` that renders empty values as its placeholder comment node, and passes the source to `ChildInserter` as is. In the per-event code, prefer methods that the optimizer can inline and that don't allocate, e.g. `RenderableOpt.toJsUndefOr` followed by `js.UndefOr`'s `@inline` ops.

So users can support their own collection types by defining a `RenderableSeq` instance, no conversions needed (§5.1). For option-like types, which hold at most one item, they define a `RenderableOpt` instance instead, which `children <--` doesn't accept. The docs explain both. The docs' "Rendering Custom Collections" section in `website/docs/documentation.md` says so.

**Invariant collections.** `scala.Array`, `js.Array`, `ew.JsArray`, `ew.JsVector` always had `RenderableSeq` instances. The gaps were places with a _fixed element type_, where invariance bites (Confirmed):

- `seqToSetter(setters: Collection[Setter[El]])`: an inferred `Array[CompositeKeySetter[CompositeAttr[Base], Base]]` is not an `Array[Setter[Div]]`. With `List` it works by covariance. Fixed by `setterSubtypeSeqToSetter` (§1, §8.1).

**Remaining gaps, not fixed:**

- `split` on a `scala.Array` doesn't compile: Airstream's `Splittable` has no `Array` instance (Confirmed). Needs an Airstream change. The "Rendering Mutable Collections" docs section implies `split` works with `scala.Array`.
- `CollectionCommand.ReplaceAll(newItems: collection.immutable.Seq[Item], ...)` (the only `children.command` command that takes a collection, added in `2665c08e`, not in v17) doesn't accept arrays. It could accept any `RenderableSeq` collection.
- Collections of strings don't work in `children <--` / `onMountInsert`, for any collection type (Confirmed).
- Nested collections of setters (`List(Array(cls("a")))`) only work where a `Modifier` is expected, not as a `Setter`. Same as v17.
- Composite keys don't accept arrays, but spliced arrays work: `cls(arr: _*)` (§3).
- `div(Array())` (empty, element type not inferable) compiles on 2.13 but not on Scala 3 ("No ClassTag available for T"). Confirmed on the working tree, probably pre-existing.


## 3. Composite keys: `CompositeValueMapper`

Composite keys (`cls`, `rel`, `partAttr`, …) only accept collections that have a `CompositeValueMapper`: `collection.Seq`-s of strings or `(String, Boolean)` tuples, nested `Seq`-s of those, `Option[String]`, `Map[String, Boolean]`, `js.Dictionary[Boolean]`. So `cls(array)` and `cls <-- streamOfArrays` don't compile, for any non-`Seq` collection (Confirmed). Same as v17.

**Decision (2026-12-07): no generic mappers.** A prototype added mappers for any `RenderableSeq` collection (`C[String]`, `C[(String, Boolean)]`, and nested `Outer[Inner[...]]`) to `object CompositeValueMapper`. It worked on both Scala versions, incl. users' `RenderableSeq` collections, but was dropped. Users can splice arrays (`cls(arr: _*)`, works on both versions and is in the docs), call `.toList`, or define their own `CompositeValueMapper`. `ArrayCollectionsSpec` pins both the splice and that `cls(Array("a"))` doesn't compile. Lessons from the prototype: §7.7.

## 4. `Option` and `js.UndefOr` as collections

### 4.1. History (Confirmed from git)

- **v17:** `Option` had its own conversions: `optionToSetter(Option[Setter[El]])`, `optionToModifier(Option[A])(A => Modifier[El])`, `nodeOptionToModifier(Option[ChildNode.Base])`, and the low-priority `componentOptionToInserter`. `div(Some(span("x")))` already worked as "0 or 1 children". `children <-- signalOfOption` did not compile: v17.2.1's `RenderableSeq` instances for `Option` / `js.UndefOr` are commented out. `child.maybe <--` was (and still is) the documented way.
- **`265e58ab` (2024-02-28, before v17.0):** `RenderableSeq` instances for `Option` / `js.UndefOr` added, but commented out.
- **`2e52ed10` (2024-08-15, "New: RenderableSeq instances for Option and js.UndefOr", v18.0.0-M1):** the instances enabled. The same commit removed the four `Option` conversions above, changed `attr.maybe(...)` to go through `seqToSetter[Option, ...]`, added a `children <--` test ("Supports Option-s as Seq-s" in `ChildrenReceiverSpec`), and routed `children <-- signalOfOption` to `child.maybe`'s receiver (with a TODO to do the same for `js.UndefOr`).
- **`2665c08e` (2026-09-09, nested dynamic inserters, #157, not in any release yet):** removed that routing, so `children <-- signalOfOption` goes through the general `ChildrenInserter`.

### 4.2. Intent

**Confirmed by the author:** treating `Option` (and `js.UndefOr`) as a 0-or-1 collection was meant to simplify the implementation, replacing the bespoke `Option` conversions with one `RenderableSeq` instance. Its effect on `children <--` was recognized as a consequence, but not intended. Other `RenderableSeq` contexts (`div(option)`, `onMountInsert`, slots, setters) come along with it, and that's fine. `cls(option)` has its own `StringOptionValueMapper`.

**Docs:** "Rendering Custom Collections" says `Option` / `js.UndefOr` work in every collection context except `children <--`. The "Modifiers" / "Empty Nodes" sections mention `Option`-s of modifiers and elements via `seqToModifier`. The "Optional children" section only mentions `child.maybe`.

### 4.3. `children <-- observableOfOption`

**Decision (2026-12-07):** `children <--` doesn't accept `Option` / `js.UndefOr`. `child.maybe <--` is the way to render an optional child. `Option` / `js.UndefOr` have `RenderableOpt` instances but not `RenderableSeq` ones, and `children <--` requires `RenderableSeq` (§2). This needs no `<--` overloads (§6.5). Its `@implicitNotFound` message points to `child.maybe <--`. Other contexts (`div(option)`, `onMountInsert`, slots, setters) keep accepting them. This never shipped in a release: v17 didn't accept it, and v18 milestones only did as a side effect of §4.2. Other alternatives: §8.3.

`child.maybe <--` and `text.maybe <--` accept `js.UndefOr` too: §4.5.

### 4.4. A user's own `RenderableText[Option[Int]]`

See §5.2 for the general case. Probe: `implicit val optIntText: RenderableText[Option[Int]]` rendering `Some(1)` as `SOME(1)` and `None` as `NONE`, in scope. **Confirmed**, same on Scala 2.13 and 3 unless noted. "Now" is layout B, "A" is the alternative layout from §8.2:

| Code | v17 | master | A | Now |
|---|---|---|---|---|
| `div(opt)`, `opt = Some(1)` | `1` | `1` | ✗ ambiguous | `1` |
| `div(opt)`, `opt = None` | (empty) | (empty) | ✗ ambiguous | (empty) |
| `div(Some(1))` | `1` | `1` | ✗ ambiguous | `1` |
| `div(None)` | ✗ ambiguous (`optionToSetter` vs `nodeOptionToModifier`) | (empty) | 3: (empty); 2.13: ✗ ambiguous | (empty) |
| `div(List(some, none))` | `1` | `1` | ✗ ambiguous | `1` |
| `div(text <-- Val(opt))` | `SOME(1)` | `SOME(1)` | `SOME(1)` | `SOME(1)` |
| Controls without a user instance: `div(Option("s"))`, `div(Some(span("x")))` | renders | renders | renders | renders |

So for static children and modifiers, an `Option` is always treated as 0 or 1 items, and a user's whole-`Option` text instance is ignored. It's only used where a `RenderableText` is required directly (`text <--`). Same as v17. Users who want their own formatting can call it explicitly (`div(optIntText.asString(opt))`) or wrap the value in their own type. The "Now" column is pinned by `UserCollectionConversionSpec`.


### 4.5. `child <--`, `child.maybe <--`, `text <--`, `text.maybe <--`

**Decision (2026-12-08):** "Review 2 final" (`r2final`) from the second design review: 7u (§8.5) with one shared member instead of one per Scala version, and `text.maybe <-- EventStream.empty` fixed. Current shapes:

- `child <--`: member `<--(Source[ChildNode.Base])`, plus extension `<--[C](Source[C])(implicit RenderableNode[C])` in `RichChildReceiver`. A typed source of text-like values (e.g. `EventStream[String]`) is rejected with `RenderableNode`'s message, which points to `text <--`.
- `child.maybe <--`: member `<--(Source[Option[ChildNode.Base] | MaybeChild])` in `object ChildOptionReceiver`, where `|` is `scala.scalajs.js.|`, plus extension `<--[Opt[_], C](Source[Opt[C]])(implicit RenderableOpt[Opt], RenderableNode[C])` in `RichChildOptionReceiver`.
- `MaybeChild` (`modifiers/MaybeChild.scala`): `final class MaybeChild(val maybeNode: js.UndefOr[ChildNode.Base])`, with two conversions at the same priority in its companion, both returning `Option[ChildNode.Base] | MaybeChild`:
  - `fromRenderableOptOfNode[Opt[_], A <: ChildNode.Base](Opt[A])(implicit RenderableOpt[Opt])`.
  - `fromRenderableOpt[Opt[_], A](Opt[A])(implicit RenderableOpt[Opt], A => ChildNode.Base)`.
- `text <--`: a single method, `[T](Source[T])(implicit RenderableText[T])`.
- `text.maybe <--`: a single method, `[Opt[_], T](Source[Opt[T]])(implicit RenderableOpt[Opt], RenderableText[T])`.
- `jsUndefOrRenderable` is in `RenderableCollectionLowPriorityImplicits`, a parent trait of `object RenderableCollection`.

**Compromises, not goals:** `MaybeChild` (a type that means nothing to users and shows up in 2.13 error messages) and the member + extension method pairs of `child <--` / `child.maybe <--` go against the design goals above. They're here only because no design without them was found that keeps every v17 mixed-type case. Removing them is still wanted.

**Why each piece (Confirmed by the matrix, §8.5, unless noted):**

- **The member methods** keep v17's mixed-type inline sources working, e.g. `child <-- stream.map { case 0 => "text"; case _ => div() }`, `Some(new Foo)` with a user's `implicit def fooToDiv`, and `Some(div())` / `Some("text")` in one source. The member's parameter type is the expected type of each value, so each value converts separately (§7.10). Sources with an explicit type that doesn't fit the member fall back to the extension method. Without members ("Option 0"), every inline mixed-type or conversion case broke.
- **`MaybeChild` instead of a plain `Option[ChildNode.Base]` member** lets inline `js.defined(...)` / `js.undefined` and custom optional types (`Just(div())`) convert per value too, on both versions. One generic `Opt[A]` conversion covers `Option`, `js.UndefOr` and users' `RenderableOpt` types: it infers `Opt = js.UndefOr` for `js.defined` / `js.undefined` on both versions (§7.12), so `js.UndefOr` needs no special case.
- **`MaybeChild` is a class we own, with the conversions in its companion**, so they apply only where the expected type involves `MaybeChild`, never to method calls (§7.13).
- **`fromRenderableOptOfNode`:** without it, `Just(textNode)` is ambiguous on Scala 3, because `TextNode => ChildNode.Base` is ambiguous between `textToTextNode` and `componentToNode`. Both conversions are needed; no priority trait is needed between them.
- **One member for both versions, via `js.|`:** on Scala 3, `js.|` is an alias of the real union. On 2.13, it's Scala.js's trait with its own conversions (`from`, `fromTypeConstructor`). `MaybeChild`'s conversions must return the member's element type, `Option[ChildNode.Base] | MaybeChild`: on 2.13 that type isn't a supertype of `MaybeChild`, so conversions returning `MaybeChild` aren't found for it, and every inline conversion case is lost ("R2-js", §8.5). The member matches `(value: Any)` with `case maybeNode: Option[ChildNode.Base @unchecked]`, since 2.13 can't type-pattern on a `js.|` value. The erased check is safe: the parameter type admits no other `Option`. On 2.13, typed `Option` sources such as `EventStream[Option[Div]]` and `Signal.fromFuture(f)` now reach the member through `js.|.fromTypeConstructor` (a free cast) instead of falling back to the extension method.
- **`Option[ChildNode.Base]` in the member** is only needed for overloaded sources like Airstream's `Signal.fromFuture(future)` / `Signal.fromJsPromise(promise)` (§7.14). Inline `Option` values don't need it, they convert to `MaybeChild`.
- **No `js.UndefOr[ChildNode.Base]` in the Scala 3 member:** a plain `X` is also a `js.UndefOr[X]` on Scala 3, so it made `child.maybe <-- Val(span())` compile. It also isn't needed for inline `js.UndefOr` (§7.12).
- **No member for `text.maybe <--`:** a `Source[Option[String]]` member breaks inline cases, because a type mismatch inside a lambda doesn't fall back to the extension method (§7.10).
- **Low-priority `jsUndefOrRenderable`:** `RenderableOpt` is contravariant, so for a source that never emits (`Opt = Nothing`, e.g. `text.maybe <-- EventStream.empty`) both built-in instances match, which was ambiguous. Now `Option`'s wins. That's the only case where both match (Inferred), and the matrix shows no other change.

**Coverage:** every case marked "compile" or "nice to have" in the matrix compiles on both versions. Every case that compiled in v17.2.1 or 18.0.0-M5 compiles, except `children <-- Option` (rejected on purpose, §4.3). Both test suites pass, including 2.13's.

**Known limits:**

- Error messages for rejected inline values are type mismatches. 2.13 says "required: `Option[ChildNode.Base] | MaybeChild` (which expands to …)". For `child.maybe <-- ev.map(_ => Option(new Object()))`, Scala 3 says "Found: Object, Required: ChildNode[Node] | Null". An `@implicitNotFound` can't help, since no implicit is missing.
- On Scala 3, an inline call to a user's overloaded method that returns `Signal[js.UndefOr[X]]` or `Signal[Maybe[X]]`, and has a `(…, initial: A): Signal[A]` overload, fails to compile (§7.14). A typed `val` works around it. The `Signal[Option[X]]` variant works, and 2.13 compiles all three (Confirmed by the second review).
- Mixed `Int` / `String` in `text <--` / `text.maybe <--` compile on Scala 3 (`Int | String` has a `RenderableText`), but not on 2.13 (`Any`).
- No version-specific files. A plain `Source[MaybeChild]` member on both versions would break `Signal.fromFuture` / `fromJsPromise` on Scala 3, which compiled in v17 ("Experiment 7c", §8.5). That's why the member uses `js.|`.

**Source compatibility vs v17.2.1** (Confirmed by the compile matrix): every matrix case that compiled in v17.2.1 still compiles, on both versions. Signatures changed in ways that only affect code that names these methods or their implicit classes, or passes arguments by hand:

- `child.maybe <--`: the member's parameter changed from `Source[Option[ChildNode.Base]]` to `Source[Option[ChildNode.Base] | MaybeChild]`, and the extension method is now `[Opt[_], C](Source[Opt[C]])(RenderableOpt[Opt], RenderableNode[C])`.
- `text <--`: the `Source[String]` overload is gone; strings go through the generic method.
- `children <--`: now a single plain method on `ChildrenReceiver`, no longer in the `RichChildrenReceiver` implicit class, and v17's `Source[Seq[ChildNode.Base]]` overload is gone.
- `text.maybe <--` is new in v18. The 18.0.0-M5 milestone also had an `Option[String]` overload, which is gone.

**Static contexts can't accept `Unit | X`** (e.g. `div(x)` where `x` is inferred as `Unit | Div`), on either version. That needs a conversion from any type `A` guarded by an implicit, which risks §6.3 on 2.13. Workaround: annotate the value as `js.UndefOr[Div]`.


## 5. Users' own instances and conversions

### 5.1. Prefer typeclasses to conversions as extension points

**Inferred:** a typeclass lookup like `RenderableSeq[Bag]` only searches for values of that type, never conversions, so it can't recurse into conversions. A user who defines `RenderableSeq[Bag]` gets `Bag` support everywhere without adding a conversion. A user who writes their own `Bag`-to-`Modifier` conversion duplicates `seqToModifier` and risks the Scala 2 divergence in §6.3. The docs recommend `RenderableSeq` instances.

A bigger, source-breaking option (not done) was replacing the `A => Modifier[El]` params with a dedicated typeclass (e.g. `ModifierLike[A, El]`). It would break users relying on "any implicit conversion to `Modifier` also works inside a collection", e.g. their own `Foo => Modifier[Div]` conversions, and would need explicit instances for nested collections, which currently work through recursion into `seqToModifier`.

### 5.2. Collections that also have a whole-collection `RenderableNode` / `RenderableText`

A type can have both a `RenderableSeq` and its own `RenderableNode` / `RenderableText` for the whole thing, e.g. a `NodeBag[String]` rendered as a `<ul>`, a `RenderableText[List[String]]` that joins with commas, or a `RenderableText[Option[Int]]` (§4.4). The docs encourage `RenderableText` instances for built-in types like `Int`, so this is plausible. For `div(x)`, both `seqToModifier` (more specific: `Collection[A]`) and `componentToNode` / `textToTextNode` (less specific: `A`) apply.

**Confirmed** on both Scala versions:

- v17, master, now (all three in the same trait): `seqToModifier` wins on specificity. The items render one by one, and the user's whole-collection instance is silently ignored.
- With `componentToNode` / `textToTextNode` in a higher trait than `seqToModifier` (layout A, §8.2): ambiguous, a compile error.
- Per §7.2, there's no trait layout where the user's whole-collection instance wins. That would need a guard like `NotGiven[RenderableText[Collection[A]]]` in `seqToModifier`, which is Scala 3-only.

Not documented yet (§10).


## 6. Scala 2 implicit resolution

### 6.1. `Collection[A]` matches almost anything

**Confirmed:** Scala 2 unifies `String` with `Collection[A]` as `Collection = Comparable`, `A = String`, via `String`'s base type `Comparable[String]`. Reproduced with:

```scala
def f[C[_], A](x: C[A]): C[A] = x
val check: Int = f("b") // error: found Comparable[String], required Int
```

So every implicit conversion taking a `Collection[A]` (`seqToModifier`, `seqToSetter`, `componentSeqToInserter`, …) is a candidate for strings and other non-collections with a one-param generic supertype. Only the `RenderableCollection[Collection]` lookup rules it out, because there's no `RenderableCollection[Comparable]`.

### 6.2. Implicit params are resolved left to right; conversion-typed params are nested conversion searches

**Inferred** (consistent with every experiment): Scala 2 resolves a candidate's implicit params left to right and stops at the first one it can't find. An implicit param of function type, e.g. `asModifier: A => Modifier[El]`, is satisfied by implicit conversions, so it starts a nested search over _every implicit conversion in scope_, including the one currently being resolved. **Confirmed** by `-Ytyper-debug` traces (§6.7): the nested searches for `RenderableSeq[...]` and then `A => Modifier[...]` appear in that order.

### 6.3. Divergence from two conversions of the same shape

**Confirmed:** in Scala 2.13, these two conversions in scope together fail every `String` child (`div("b")`) with "diverging implicit expansion":

```scala
implicit def seqToModifier[A, Collection[_], El](modifiers: Collection[A])(implicit
  asModifier: A => Modifier[El],             // conversion param first
  renderableSeq: RenderableSeq[Collection]
): Modifier[El]

implicit def seqToSetter[A, Collection[_], El](setters: Collection[A])(implicit
  asSetter: A => Setter[El],                 // conversion param first
  renderableSeq: RenderableSeq[Collection]
): Setter[El]
```

Evidence: hiding either one (`import api.{seqToSetter => _, _}`) fixes it; moving `RenderableSeq` first in `seqToSetter` fixes it.

**Confirmed:** the same happens with v17-shaped Laminar (only `seqToModifier` has this shape) plus a user-defined conversion of the same shape, with the conversion param first, even under `import L._`. It doesn't happen if the user's conversion has the conversion param last, or if `seqToModifier` has `RenderableSeq` first. So this was a v17 bug, fixed by reordering `seqToModifier`'s params. Re-confirmed for layout B (2026-12-07): with the conversion param first again, 2.13 has 9 divergence errors in `UserCollectionConversionSpec`, under both `import L._` and `import api._`. Example user code (in `UserCollectionConversionSpec`):

```scala
implicit def myFoldableToModifier[F[_], A, El <: ReactiveElement.Base](fa: F[A])(implicit
  asModifier: A => Modifier[El],
  foldable: MyFoldable[F]
): Modifier[El]
```

**Confirmed:** a single self-recursive conversion of this shape is fine: v17's `seqToModifier` alone compiled.

**Inferred mechanism:** for `"b"`, each conversion matches `String` as `Comparable[String]` (§6.1), then searches `String => Modifier[El]` (or `=> Setter[El]`) _before_ its `RenderableSeq[Comparable]` lookup would rule it out (§6.2). That nested search tries the other conversion, which does the same. Scala 2 tolerates one conversion recursing into itself (it gives up on that branch and `textToTextNode` wins), but turns mutual recursion between two conversions into a hard error.

**Not fixable by Laminar (Inferred, untested):** two _user_ conversions of this shape, both conversion-param-first, could recurse into each other. The mitigation is documenting `RenderableSeq` as the extension point (§5.1).

**Rule:** in any implicit conversion, put the cheap, discriminating implicit params first, and conversion-typed params (`A => X`) last.

### 6.4. Divergence error messages and diagnostics are unreliable

- **Confirmed:** the "starting with method X" part of a Scala 2 divergence error names whichever candidate was being tried when divergence was detected, not the culprit. It blamed `componentSeqToInserter`; hiding that moved the blame to `componentToInserter`; the actual culprits were `seqToSetter` + `seqToModifier`.
- **Confirmed:** `-Vimplicits` adds no detail to divergence errors in 2.13.18, and only reports failures that end up in error messages.
- What worked instead: hiding individual implicits with import selectors, bisecting changes, and `-Ytyper-debug` in a minimal repro (§9).

### 6.5. Overloads hurt error messages

**Confirmed:** overloading a method like `children <--` turns errors for wrong argument types (e.g. `children <-- Val(1)`) into long "None of the overloaded alternatives …" (Scala 3) / "overloaded method <-- with alternatives … cannot be applied" (2.13) errors that list every alternative, instead of a short type mismatch or a custom `@implicitNotFound` message. **Policy:** we prefer to avoid overloads of `<--`, to keep compiler error messages free of this noise. `2665c08e` removed `children <--`'s `Source[Seq[ChildNode.Base]]` overload partly for this reason. `child <--` and `child.maybe <--` have a member method plus a generic extension method. That isn't technically an overload, but it's a compromise, not a design choice (§4.5, §7.10). Overload resolution also happens before implicit search, so an overload that matches more specifically is chosen even if its implicits then fail. Not Scala 2-specific.

### 6.6. Import style changes resolution (Unexplained)

**Confirmed:** with the old param order (§6.3), the divergence only happened when implicits came from `import com.raquo.laminar.api._` (a wildcard import of `api`'s package object, which extends `Implicits`). All of these compiled with the same code:

- `import com.raquo.laminar.api.L._`
- named imports of the same six conversions from `com.raquo.laminar.api`
- a wildcard import of a plain `object X extends Implicits`

The element type didn't matter (HTML, SVG, MathML all failed under `api._`). It looked SVG/MathML-specific only because `MathMlSpec` and `SvgSpec` happen to use `import com.raquo.laminar.api._`, while HTML specs use `import L._`.

**Re-confirmed (2026-12-07)** with variant 2 of §8.1 on top of master: only `ApiImportCollectionsSpec`, `MathMlSpec` and `SvgSpec` diverged, and none of them imports a Laminar conversion by name, so this is not the §6.8 artifact.

**Retracted:** we also believed that with the current layout, a user's conversion-param-first conversion diverged under `import api._` only. That was the §6.8 artifact in the test file, not an import-style difference.

**Unexplained:** why the package-object wildcard import differs. **Speculation:** candidate ordering or divergence tracking differs for implicits imported from a package object, and Scala 2's divergence detection depends on the order in which candidates are tried. Consequence: some 2.13 resolution problems only show up under one import style, which is why `ApiImportCollectionsSpec` exists.

### 6.7. `Array.apply` overloads need a placeholder conversion

**Confirmed:** in 2.13, inline `Array(...)` literals where a Modifier is expected (`div(Array("a", "b"))`, `div(Array(span("x")))`, `div(Array(cls("a")))`) compile with v17's exact `seqToSetter(setters: Collection[Setter[El]])(implicit RenderableSeq[Collection])`, and fail if that conversion is removed, or replaced by either of the generalized versions (conversion-param or type-bound, at either priority). With the type known up front (`Array[String]("a", "b")`, `val arr = Array(...); div(arr)`, or `List(...)`), no such conversion is needed. Scala 3 isn't affected.

**Confirmed mechanism**, traced with `-Ytyper-debug` in a minimal repro outside Laminar (copies of `seqToModifier`, `seqToSetter`, `RenderableText`, `RenderableSeq` only):

1. `Array.apply` has nine overloads: `Unit`, `Double`, `Int`, …, `Boolean`, and the generic `[T: ClassTag](xs: T*)`. With an expected type of `Modifier[Div]`, scalac first drops every overload whose _result type_ has no implicit view to `Modifier[Div]`. This happens before the argument types are checked.
2. For `Array[Int]`, the view exists (`seqToModifier` + `RenderableText[Int]`). Most other primitive overloads are dropped.
3. For the generic overload, it searches for a view from `Array[?T]`, with `T` not yet inferred.
   - Without `seqToSetter`: `seqToModifier` needs `?T => Modifier[Div]`, and the `RenderableText[?T]` search can't choose among several instances, so it fails. The generic overload is dropped, only e.g. the `Int` overload remains, and the error is "found String, required Int" (the repro) or "overloaded method apply with alternatives … cannot be applied to (String, String)" (Laminar).
   - With v17's `seqToSetter`: `Array[?T]` unifies with `Array[Setter[El]]` and `RenderableSeq[Array]` is found, so the view "exists" and the generic overload stays.
   - With a bound `Collection[S]`, `S <: Setter[El]` (either type param order): scalac can't show that `?T <: Setter[El]`, so the generic overload is dropped.
4. The arguments then fix `T = String`, and the real search for `Array[String] => Modifier[Div]` resolves to `seqToModifier`. `seqToSetter` is considered too, and fails.

So v17's `seqToSetter` makes these literals compile _by accident_: it's the only conversion from `Array[?T]` whose implicit params don't depend on the element type. **Confirmed** detail: with only _one_ `RenderableText` instance in scope, the repro compiled without `seqToSetter`, because Scala 2 picked the single candidate for `?T`. Laminar has many.


### 6.8. A named import plus a wildcard import of the same implicit disables it

**Confirmed:** in 2.13, `UserCollectionConversionSpec` had a file-level `import com.raquo.laminar.api.L.{li, textToTextNode, ul}`, and one test did `import com.raquo.laminar.api._`. In that test, the user's conversion-param-first conversion (§6.3) diverged for every `String` child. Moving the named import into the one object that needed it fixed it. The same test body compiled in a separate file, and on Scala 3.

**Inferred mechanism:** Scala 2 name binding. Both imports bind the name `textToTextNode` (the outer one explicitly, the inner one by wildcard). An implicit is only eligible if its name refers to it unambiguously at the use site, so neither is. With no text conversion, the nested `String => Modifier` search (§6.2) recurses into the user's conversion and diverges.

**When it happens (Inferred):** the named import and the wildcard import must bind the name to _different_ symbols. `api.textToTextNode` and `L.textToTextNode` are the same method (inherited from `LowerPriorityImplicits`), but reached through different prefixes (`api`'s package object vs `L`), so `import api._` plus `import L.textToTextNode` conflict. In the same file, the test with `import L._` plus the file-level `import L.textToTextNode` compiled, presumably because both bind the same member `L.textToTextNode`. Not checked: other combinations, e.g. a named import from `api` with `import L._`.

**Lesson:** Laminar's wildcard imports may not be compatible with additional imports of implicits by name (§1 rules). Before blaming a layout for a 2.13-only failure, check the failing file's imports. In tests, import Laminar conversions by name only in the narrowest scope that needs them, or not at all.

## 7. Priority, specificity, scope, and expected types (both Scala versions)

### 7.1. Priority comes from the owner trait

Implicits defined in a trait take precedence over those inherited from its parent traits. Laminar uses this: `trait Implicits extends ImplicitsPlatformSpecific with Implicits.LowPriorityImplicits with CompositeValueMapper.Implicits`, `LowPriorityImplicits extends LowerPriorityImplicits`, and `LowerPriorityImplicits extends LowestPriorityImplicits`. **Confirmed:** in Scala 2, an object can't extend a trait nested in itself (`object X extends X.LowPriority` is an "illegal cyclic reference"); put such a trait outside the object.

### 7.2. Priority and specificity are weighed together

**Inferred** from the spec and consistent with all experiments: when two candidates apply, each gets a point for being "as specific as" the other (by parameter types) and a point for its owner deriving from the other's owner. The one with more points wins; a tie is ambiguous. Consequences, all **Confirmed** by experiment:

- A more specific candidate in a _lower_-priority trait ties with a less specific one in a higher-priority trait, which is ambiguous. E.g. `setterSubtypeSeqToSetter` in a lower trait than `seqToModifier`; `seqToModifier` in a lower trait than `componentToNode` (§5.2).
- Two candidates that are mutually "as specific" in the same trait are ambiguous; putting one in a lower-priority trait resolves it.
- **Confirmed:** IntelliJ's Scala plugin may not resolve by specificity alone where scalac does (`setterSubtypeSeqToSetter` vs `seqToModifier` in one trait). Making the more specific candidate also win on priority avoids such false editor errors.
- **Inferred:** the distance between traits doesn't matter, the priority point is all-or-nothing. So a more specific candidate can never be made to _lose_ to a less specific one by priority alone, only to tie. It can only win (same trait, or higher priority).

### 7.3. Scala 3.6+ prefers more general givens, but not for conversions

Since Scala 3.6 (warnings in 3.5), when two givens / implicit values both match and one's type is a subtype of the other's, the _more general_ one wins (it used to be the more specific one). **Inferred:** this compares the instances' types; implicit conversions, which have an explicit param, are still ranked by their param types as in overloading. **Confirmed** on 3.8.4: `setterSubtypeSeqToSetter` beats `seqToModifier`, and `seqToModifier` beats `textToTextNode`, both on param specificity. Where it can matter: choosing between typeclass instances (e.g. a user's `RenderableText[Foo]` vs a supertype or generic instance).

### 7.4. Overlap between `seqToSetter` and `seqToModifier`

`Setter[El] <: Modifier[El]`, so wherever a `Modifier` is expected, both conversions can apply to a collection of setters. Where a `Setter` is expected, only the setter conversions can.

- **Confirmed:** v17's exact `seqToSetter(Collection[Setter[El]])` beats `seqToModifier(Collection[A])` in the same trait (more specific), and also from a higher trait.
- **Confirmed:** a conversion-param `seqToSetter(Collection[A])(A => Setter[El])` in the same trait as `seqToModifier` is ambiguous with it in Scala 3.

### 7.5. Scala 3 needs related conversions to share an owner

**Confirmed:** in Scala 3, v17's exact `seqToSetter` plus `setterSubtypeSeqToSetter`, both in `Implicits` next to `seqToModifier`, resolve correctly everywhere. Moving the subtype version to a lower-priority trait than `seqToModifier` made them ambiguous (§7.2).

### 7.6. Scala 2 and 3 disagree on specificity with bounded type params

**Confirmed:** `seqToSetter(Collection[Setter[El]])` vs `setterSubtypeSeqToSetter(Collection[S])` with `S <: Setter[El]`, both in `Implicits`:

- Scala 3: the exact one is more specific, no ambiguity.
- Scala 2: ambiguous whenever the collection's element type is _exactly_ `Setter[X]`. That's the inferred type for mixed setter types, e.g. `List(cls("a"), title("t"))` (LUB is `Setter[HtmlElement.Base]`), which compiles in v17. Same-typed setters (e.g. `List(minAttr("10"), maxAttr("20"))`, LUB `SimpleKeySetter[...]`) are unaffected.

**Inferred:** Scala 2's "as specific as" check doesn't see the exact version as more specific when the other has a bounded type param. Scala 2 has no `NotGiven` to exclude `S = Setter[X]` from the subtype version.

**Resolution (Confirmed):** put the exact version in a higher-priority trait than the subtype version (§1).

### 7.7. Imported implicits shadow companion-object implicits

**Confirmed:** implicits in lexical scope (imports, incl. `import L._`) are searched before the implicit scope (companion objects of the types involved), and the latter is only searched if the former finds nothing. With the prototype's generic `CompositeValueMapper` instances (§3) in `CompositeValueMapper.Implicits` (imported via `L._`), a user's `CompositeValueMapper[Nel[String]]` in `Nel`'s companion object was _silently ignored_ in favour of the generic one. Imported user mappers still won (more specific, no tie on priority). Moving the generic instances to `object CompositeValueMapper` fixed it.

General lesson: generic fallback instances belong in the typeclass's companion object, not in an imported implicits trait, so they never shadow users' companion-object instances. `RenderableCollection` / `RenderableSeq` instances follow this pattern.

### 7.8. Implicit scope of a typeclass doesn't include its subtypes' companions

This is why all built-in `RenderableSeq` instances live in `object RenderableCollection` (§2): a search for `RenderableCollection[List]` wouldn't see `object RenderableSeq`, while a search for `RenderableSeq[List]` does see its parent's companion. It also affected the dropped `Option` routing prototype (§8.3). **Confirmed:** the implicit scope of `RenderableInserter[Span]` includes `RenderableInserter`'s companion (and those of `Span`'s parts), but not `RenderableNode`'s, even though `RenderableNode extends RenderableInserter`. So for plain Laminar nodes, `children <--` resolves `RenderableInserter.inserterRenderable: RenderableInserter[Inserter]` (nodes are `Inserter`-s, and the typeclass is contravariant), not `RenderableNode.nodeRenderable`. Conversely, the implicit scope of `RenderableNode[Span]` _does_ include `RenderableInserter`'s companion (a base class), so an implicit node instance in both companions makes `RenderableNode[Span]` ambiguous.

### 7.9. Contravariant typeclasses overlap with generic instances

`RenderableCollection[-Collection[_]]`, `RenderableText[-A]`, `RenderableInserter[-A]` and `CompositeValueMapper[-V]` are contravariant, so e.g. `CompositeValueMapper[collection.Seq[String]]` also serves `List[String]`, and a user's `RenderableText[Option[Int]]` also serves `Some[Int]` and `None.type`. A generic `CompositeValueMapper[C[String]]` (via `RenderableSeq[C]`, §3) would also match `List[String]` (via the contravariant `RenderableSeq[collection.Seq]`). This overlap needs priority or placement (§7.7) to resolve. Contravariance did not cause the divergences in §6.3.


### 7.10. A member method gives inline sources an expected type; an extension method is the fallback

**Confirmed** on both versions: for `receiver <-- source`, a member `<--` is tried before an implicit-class extension `<--`. The member's parameter type becomes the expected type of the argument, and it flows into inline lambdas (`stream.map(i => ...)`) and calls like `Val(...)`. So each value in the lambda is checked against, and implicitly converted to, the member's element type separately. That's what makes mixed-type sources like `stream.map { case 0 => "text"; case _ => div() }` work with `child <--`'s `Source[ChildNode.Base]` member, and per-value conversions like `Some(new Foo)` work with `child.maybe <--`'s member.

- A source with an explicit type that doesn't fit the member's parameter (e.g. `val s: EventStream[Comp]`) makes the member not applicable, and the compiler falls back to the extension method. Same for a call whose result type is inferred without help from the expected type, e.g. a non-overloaded method returning `Signal[Option[A]]`.
- A type mismatch _inside_ the argument, e.g. inside the lambda, is a hard error: no fallback to the extension method. E.g. with a member taking `Source[Option[ChildNode.Base]]`, `child.maybe <-- stream.map(_ => Just(div()))` fails even though the extension method would accept it.
- **Unexplained:** with a `Source[Option[ChildNode.Base]]` member, `child.maybe <-- EventStream.fromValue(Just(div()))` fell back to the extension method on 2.13, but was a hard error on Scala 3.

### 7.11. Overloading kills expected-type propagation

**Confirmed** ("Option 3", §8.5): with two member overloads, e.g. `<--(Source[Option[ChildNode.Base]])` and `<--(Source[js.UndefOr[ChildNode.Base]])(implicit DummyImplicit)`, inline sources that need per-value conversions (`Some("text")`, `Some(new Foo)`, mixed element types) stopped compiling on both versions. **Inferred:** with overloads, the argument is typed without the expected type first, so values aren't converted one by one. This is in addition to §6.5's noisy error messages.

### 7.12. Inferring `Opt[A]` from `js.UndefOr` values

**Confirmed** on both versions: a conversion from `Opt[A]` (with `Opt[_]` a type param) infers `Opt = js.UndefOr` for inline `js.defined(x)` and `js.undefined`, when each value is converted separately (§7.10). **Inferred:** `js.defined` and `js.undefined` are declared to return `js.UndefOr[A]`, and both compilers unify `Opt[A]` with the alias before expanding it to `A | Unit` on Scala 3.

**Confirmed:** `text.maybe <--[Opt[_], T](Source[Opt[T]])` also accepts inline `if (...) js.defined("a") else js.undefined` on Scala 3. The earlier belief that Scala 3 can't infer `Opt` from such sources, which motivated a `MaybeOf` bridge typeclass with a Scala 3-only instance for `Unit | X` unions, was wrong for this signature: removing `MaybeOf` changed no matrix cell (§8.5).

**Confirmed** on Scala 3: a plain `X` is also a `js.UndefOr[X]` (`X | Unit`). So a member parameter type that lists `js.UndefOr[ChildNode.Base]` accepts plain elements, e.g. `child.maybe <-- Val(span())`.

**Confirmed** on 2.13: `js.|` is a class with implicit conversions, not a union. Using `Option[ChildNode.Base] | js.UndefOr[ChildNode.Base]` as the 2.13 member type broke inline `Some(...)` values that need a conversion (`Some(Comp(...))`, `Some("text")`, `Some(new Foo)`): `Some.apply` no longer infers `A = ChildNode.Base` from the expected type ("Option 4u", §8.5).

### 7.13. A broad conversion needs a target type we own, holding the conversions in its companion

**Confirmed** ("Experiment 6a", §8.5): conversions from `Opt[A]` straight to `Option[ChildNode.Base]`, placed in `object ChildNode` so that they're in the implicit scope of the member's `Source[Option[ChildNode.Base]]`, broke Laminar's own `src/main` on both versions. `ChildNode`'s companion is also in the implicit scope of `js.UndefOr[ChildNode.Base]`, so calls like `.filter`, `.nonEmpty` and `.get` on such values became ambiguous with Scala.js's own `undefOr2ops`. **Inferred:** putting the conversions in `L._` instead would move the same hijacking into users' code.

The fix is where the conversions live, not what the target's members are. For a method call `x.foo(...)` where `x`'s type has no `foo`, the compiler only looks for conversions in lexical scope (imports) and in the companions of `x`'s type and its parts. It never looks in the target type's companion. **Confirmed** on both versions with a standalone repro: a `MaybeChild` stand-in with a public `filter` member, and the conversion in its companion. `take(Box(node))` (expected type `MaybeChild`) converted, but `Box(node).filter(...)` and `Box(node).maybeNode` failed with "value filter is not a member of Box[Node]".

So a broad conversion like this should target a dedicated class we own, like `MaybeChild`, with the conversions in its companion. That companion is only searched when the expected type involves the class, i.e. inside the `child.maybe <--` parameter. A target like `Option` can't do this: its companion isn't ours, so the conversions have to sit somewhere widely searched. Keeping `MaybeChild` free of useful members is only an extra guard, for code that imports `MaybeChild._`.

### 7.14. Scala 3 may choose an overload with the wrong number of arguments

**Confirmed** on Scala 3.8.4, 3.9.0, 3.10.1 and 3.11.0-RC1-bin-20261208-7cb8343-NIGHTLY, without Laminar (`wip/scala3-overload-repro/`):

```scala
class Src[+A]
class M

def over[A](a: List[A]): Src[Option[A]] = ???
def over[A](a: List[A], initial: A): Src[A] = ???

val b: Src[M] = over(List(1)) // Found: (1 : Int), Required: M
```

Only the first `over` takes one argument, but Scala 3 checks the call against the second one, whose result `Src[A]` fits the expected type with `A := M` (`-explain` shows that constraint). The error lands inside the argument, so with a member `<--(Src[M])` there's no fallback to an extension method (§7.10). Scala 2.13 picks the first alternative: `found Src[Option[Int]], required Src[M]`, and falls back. Not overloaded, or with a second alternative whose result can't fit (e.g. `Src[Int]`), Scala 3 behaves like 2.13.

This is why Airstream's `Signal.fromFuture(future)` / `Signal.fromJsPromise(promise)`, each overloaded with an `(..., initial: => A): Signal[A]` variant, fail inline with a `Source[MaybeChild]` member on Scala 3. Listing `Option[ChildNode.Base]` in the Scala 3 member makes the one-argument alternative's `Signal[Option[A]]` fit, so Scala 3 picks it. No existing Scala 3 issue found; [scala/scala3#17360](https://github.com/scala/scala3/issues/17360) is a different overload limitation. A draft report is in `wip/scala3-overload-repro/ISSUE.md`.

### 7.15. `TextNode` is ambiguous as an `A => ChildNode.Base` on Scala 3

**Confirmed** on Scala 3: inside a conversion that takes `toNode: A => ChildNode.Base`, `A = TextNode` is ambiguous between `textToTextNode` (`TextNode` has a `RenderableText`) and `componentToNode` (it has a `RenderableNode`). Fixed by a separate conversion for `Opt[A <: ChildNode.Base]` that needs no `toNode` (§4.5). With `MaybeChild`'s two conversions at the same priority, the node one wins on both versions.


## 8. Decision log

### 8.1. `seqToSetter` for invariant collections of setter subtypes

Goal: `val s: Setter[Div] = Array(cls("a"))` and `onMountSet(_ => Array(cls("a")))` should compile. Neither Scala version could do this in v17. All outcomes Confirmed.

| # | `seqToSetter` variant(s) | Placement | Scala 3 | Scala 2.13 |
|---|---|---|---|---|
| 0 | v17: exact `Collection[Setter[El]]` | `Implicits` | Arrays of subtypes as `Setter` don't compile | Same |
| 1 | `Collection[A]` + `A => Setter[El]` | `Implicits` | Ambiguous with `seqToModifier` | Not tried |
| 2 | Same, conversion param first | `LowerPriorityImplicits` | OK | Divergence under `api._` import (§6.3, §6.6) |
| 3 | Same, `RenderableSeq` first | `LowerPriorityImplicits` | OK, but result is `Modifier` in Modifier contexts (§1) | Inline `Array(...)` literals break (§6.7) |
| 4 | Bound: `Collection[S]`, `S <: Setter[El]`, `El` or `S` first | `Implicits` | Compiles | Inline `Array(...)` literals break (§6.7) |
| 5 | Bound | `LowerPriorityImplicits` | Not tried alone | Inline literals break; ambiguous in `WhenSpec` |
| 6 | Exact (0) + bound (4) | Both in `Implicits` | All tests pass | Mixed setter types ambiguous (§7.6), incl. v17 code like `div(List(cls("a"), title("t")))` |
| 7 | Exact (0) + bound (4) | Exact in `Implicits`, bound in `LowerPriorityImplicits` above `seqToModifier` | Bound ambiguous with `seqToModifier` (§7.2) | Same |
| 8 (A) | Exact (0) + bound (4) | Exact in `Implicits`; bound + `seqToModifier` in `LowerPriorityImplicits`; inserters in `LowestPriorityImplicits` | All tests pass | All tests pass. Whole-collection renderables ambiguous (§5.2) |
| 9 (B) | Same as 8, plus `textToTextNode` + `componentToNode` moved to `LowerPriorityImplicits` | Exact in `Implicits`; bound, `seqToModifier`, `textToTextNode`, `componentToNode` in `LowerPriorityImplicits` | All tests pass | All tests pass. IntelliJ: false ambiguity errors between bound and `seqToModifier` |
| 10 | Wildcard: `Collection[_ <: Setter[El]]`, replacing both | `Implicits` | ✗ E043 "unreducible application of higher-kinded type Collection to wildcard arguments" | All tests pass, incl. inline literals and mixed setter types |
| 11 | Same as 9, but bound moved to its own `LowPriorityImplicits` between `Implicits` and `LowerPriorityImplicits` | §1 | All tests pass | All tests pass. No IntelliJ false errors |

Variants 8 and 9 were first validated in a minimal repro (§9) on both Scala versions, including runtime types, before being applied to Laminar. Variant 10 was checked by the review session (2026-12-07); it would be the simplest option if Scala 3 accepted it. An earlier note that variant 9 diverges under `import api._` on 2.13 was the §6.8 artifact.

### 8.2. Layout A vs B

**Decision (2026-12-07): layout B (§1), for now.** The two differ only in whether `textToTextNode` / `componentToNode` are in `Implicits` (A) or in `LowerPriorityImplicits` with `seqToModifier` (B). Confirmed trade-offs:

| Case | v17 / master | A | B |
|---|---|---|---|
| Whole-collection `RenderableNode` / `RenderableText` (§5.2), both versions | items one by one | ✗ ambiguous | items one by one |
| User conversion, conversion param first, 2.13, `import L._` | ✗ diverges | ✓ | ✓ |
| Same, 2.13, `import api._` | ✗ diverges | ✓ | ✓ (§6.8) |
| `div(None)` with a user `RenderableText[Option[Int]]` in scope, 2.13 | ✗ ambiguous | ✗ ambiguous | renders nothing |

B is v17 parity or better everywhere, with no known downside vs A on either Scala version. A turns v17-compiling code into compile errors, but would be the better choice if whole-collection `RenderableText` / `RenderableNode` instances are declared unsupported: its compile error beats B silently ignoring the user's instance. Scala 3.6+'s given prioritization doesn't affect this choice (§7.3).

### 8.3. `children <-- observableOfOption`: alternatives dropped

Decision: §4.3. These prototypes were tried before it, when the goal was to route `Option` sources to `child.maybe` instead of rejecting them. All worked on both Scala versions:

- **An `Option`-specific `<--` overload** routing to `child.maybe`, or rejecting with a sealed-trait implicit param annotated `@implicitNotFound("... Use child.maybe <-- instead")`. Dropped for the error messages (§6.5). Also can't cover `js.UndefOr` in Scala 3: `js.UndefOr[A]` is `A | Unit`, so a `Source[js.UndefOr[A]]` overload matches every source and makes every `children <--` call ambiguous. And `Option`-s of inserters wouldn't compile when routing.
- **Routing inside the single method:** `private[laminar]` members `RenderableSeq.toOptionFn: Option[Collection[A] => Option[A]]` and `RenderableInserter.asRenderableNode: Option[RenderableNode[Component]]`, checked at runtime, no casts. Worked for `Option` and `js.UndefOr`, with unchanged error messages. But for plain nodes it needed the implicit `nodeRenderable` moved to `object RenderableInserter` (with `inserterRenderable` in a lower-priority trait outside it, §7.1), because of §7.8. Too much machinery for the gain.


### 8.4. Two priority levels instead of three: rejected

Tried (2026-12-07): drop `LowestPriorityImplicits` by moving `componentToInserter` / `componentSeqToInserter` into a new `object Inserter`, so they'd be found via implicit scope. Scala 3: all tests pass. 2.13: the user-conversion tests in `UserCollectionConversionSpec` diverge ("starting with method componentSeqToInserter in object Inserter"); nothing else fails.

**Inferred cause:** Laminar elements are `Inserter`-s (`ChildNode extends StaticInserter`), so the `Inserter` companion is in the implicit scope of every `Modifier[El]` context, and its conversions become candidates there. `Slottable`'s companion isn't an option either, because `onMountInsert` expects a plain `Inserter`.

So the three levels stay.

### 8.5. `child.maybe <--` design: options compared

Goal: `RenderableOpt` should work like `RenderableSeq`, so `Option`, `js.UndefOr` and users' optional types work in `child.maybe <--` / `text.maybe <--`, without losing v17's mixed-type and conversion cases (§4.5). Every option was compiled against the same ~110 cases on Scala 2.13.18 and 3.8.4. The results, with v17.2.1 and 18.0.0-M5 as reference columns, are in the local compile matrix `wip/receiver-matrix.html`, built by `wip/matrix-harness/` (see its README). Sources of the main options are in `wip/option*/`, and the design reviews' write-ups in `wip/maybe-design-review.md` and `wip/review2/report.md`. These files aren't committed.

| Option | `child.maybe` member | Result vs 7u (Confirmed) |
|---|---|---|
| v17.2.1, 18.0.0-M5 | `Source[Option[ChildNode.Base]]` | No `js.UndefOr` or custom optional types at all |
| 0 | none, extension only | Breaks every inline mixed-type or conversion case, incl. for `child <--` |
| 1 | `Source[Option[ChildNode.Base]]`, plus `MaybeOf` extension | Loses inline `js.UndefOr` and custom types on both versions, and on Scala 3 also `Val(js.defined(...))`, `EventStream.fromValue(js.defined(...))` and the `Just` equivalents |
| 2 | `MaybeChild` (+ `Option` / `js.UndefOr` in the Scala 3 union), with a `js.UndefOr` conversion, a 2.13 / 3 split of the node conversion, and `MaybeOf` | Same cells as 7u, except it accepts plain elements on Scala 3. More code: 3 conversions in 3 priority levels |
| 3 | two overloads, `Option` and `js.UndefOr` | Breaks inline `Option` cases that need conversions (§7.11) |
| 4 | `Source[Option[ChildNode.Base]]` (+ `js.UndefOr` on Scala 3), no `MaybeChild`, no `MaybeOf` | Loses inline custom types on both versions (on Scala 3 also `Val(Just(...))`, `EventStream.fromValue(Just(...))`), and inline `js.UndefOr` on 2.13. Accepts plain elements on Scala 3 |
| 4u | 4 with `Option[Node] \| js.UndefOr[Node]` on both versions | Also breaks inline `Some(...)` conversions on 2.13 (§7.12) |
| 5 | 4 plus a Scala 3-only `MaybeChild` | Loses inline `js.UndefOr` and custom types on 2.13. Accepts plain elements on Scala 3 |
| 6a | conversions straight to `Option[ChildNode.Base]` in `object ChildNode` | Laminar itself doesn't compile (§7.13) |
| 7 | 7u, keeping `js.UndefOr[Node]` in the Scala 3 union | Accepts plain elements on Scala 3 |
| 7c | `Source[MaybeChild]` on both versions, no platform-specific code | Loses `Signal.fromFuture` / `fromJsPromise` on Scala 3 (§7.14) |
| 7t | 7 plus a `text.maybe` member `Source[Option[String]]` | Fixes `text.maybe <-- EventStream.empty`, breaks several inline `text.maybe` cases |
| 7u | `Source[MaybeChild]` on 2.13, `Source[Option[ChildNode.Base] \| MaybeChild]` on Scala 3, shared `MaybeChild` | The baseline of this table. Everything wanted compiles except `text.maybe <-- EventStream.empty` |
| 7u2 | 7u, with no intermediate `map` observables and `toJsUndefOr` in hot paths | Same cells |
| R2-js | one shared member via `js.\|`, conversions returning `MaybeChild` | Loses every inline conversion case on 2.13 |
| R2-js2 | R2-js with conversions returning `Option[ChildNode.Base] \| MaybeChild` | Same cells, no version-specific files |
| R2-x10 | 7u2 with a low-priority `jsUndefOrRenderable` | Also compiles `text.maybe <-- EventStream.empty` |
| Review 2 final (chosen) | R2-js2 plus R2-x10 | Same cells, plus `text.maybe <-- EventStream.empty`, no version-specific files |

Also dropped along the way:

- **`MaybeOf[A, TC]`**, a bridge typeclass for the extension methods (`A <:< Opt[C]`, plus a Scala 3-only instance for `Unit | X` unions): redundant, a plain `[Opt[_], C](Source[Opt[C]])` signature compiles the same cells (§7.12).
- **`RenderableNodeOrText`**, a bridge for `child <--` that fell back from `RenderableNode` to `RenderableText`: unneeded once the member methods were back. Typed sources of text-like values use `text <--`.
- **Only `Option` and `js.UndefOr`, no custom optional types:** not simpler with 7u, because the same two `MaybeChild` conversions serve inline `js.UndefOr` on 2.13 and custom types.


## 9. Experimental techniques that worked

- **Check imports first:** a 2.13-only failure in one test file may come from that file's own imports (§6.8). Try the same code in a fresh file.
- **Probes:** small objects / specs in `src/test/scala/com/raquo/laminar/probe/` (shared, so both Scala versions compile them), deleted afterwards along with their class files in `target/scala-*/test-classes/com/raquo/laminar/probe`.
- **Running 2.13:** `sbt -batch -Dsbt.color=false "++2.13" "Test/compile"` (or `"test"`). The default is Scala 3. `notes/Testing.md` says not to run the Scala 2 suite routinely, but implicits changes must be checked on 2.13: most of the problems above were 2.13-only.
- **Minimal repro outside Laminar:** a few files with stand-in `Modifier` / `Setter` / `RenderableSeq` / `RenderableText` traits and copies of the conversions under test, compiled with `scala-cli compile --server=false -S 2.13.18 ...` (or `-S 3.3.6`). Seconds per run instead of minutes, and both Scala versions. Make each conversion return a distinct class to see which one won at runtime (`scala-cli run`).
- **Trace implicit search:** `scala-cli compile ... -O -Ytyper-debug` in a minimal repro, then grep the log for `searching for adaptation to pt=` and `search #N] success`. Give every `def` an explicit result type, otherwise `-Ytyper-debug` can crash with a cyclic reference.
- **Reveal an inferred type:** assign to a wrongly typed val, e.g. `val check: Int = f("b")`, and read the error.
- **Find the culprit implicit:** hide one at a time with import selectors, e.g. `import com.raquo.laminar.api.{seqToSetter => _, _}`.
- **Compile matrix:** for API shapes with many cases and several candidate designs, compile every case against every candidate on both Scala versions, one file per case, in a separate repo clone per candidate (`wip/matrix-harness/`, §8.5). It caught regressions that spot checks missed, e.g. §7.14. Keep reference columns for released versions, and never report a cell without compiling it.
- **Newer and nightly compilers:** `scala-cli compile --server=false -S 3.nightly file.scala`, or a specific nightly with `-S <version> -r https://repo.scala-lang.org/artifactory/maven-nightlies`. Release and nightly version lists: `maven-metadata.xml` under `org/scala-lang/scala3-compiler_3/` on Maven Central and on that repo.
- **See the constraint behind a Scala 3 type mismatch:** `-explain` prints the type variables and their instantiations, and the method signature that was being checked. That's how §7.14 was found.
- **Check which instance was chosen:** `assert(implicitly[CompositeValueMapper[List[String]]] eq StringSeqValueMapper)`, or give a test instance a recognizable output. For inserters, the rendered DOM shape tells them apart (e.g. `child.maybe` leaves one sentinel, `ChildrenInserter` two).
- **Compare error messages:** compile a throwaway file with the wrong-typed calls on both versions, before and after a change.
- **Compare against older code:** `git clone --local . <scratch-dir>` and symlink `node_modules`. `git worktree` doesn't work: the build's git-based versioning fails with "Bare Repository has neither a working tree, nor an index". In the clone, `git checkout --detach v17.2.1` (after `git reset --hard` and `git clean -fd -e node_modules`) to test the real v17. v17's `L` doesn't export `RenderableText`, import it from `com.raquo.laminar.modifiers`. A clean clone is also good for prototyping without touching the working tree. Copy uncommitted files into it to probe the current state, e.g. when another sbt may be running in the main folder.
- **Probe many cases where some don't compile:** one case per line, compile, comment out the lines that errored (recording the error), then run the rest. This gives a full compiles / runtime-output matrix per version in two builds. For compile-time-only checks, ScalaTest's `assertTypeError` / `assertCompiles` work on both versions (but don't see errors from phases after typer, like `@compileTimeOnly`).
- **Bisect a change:** apply parts of the diff to the clone one at a time (e.g. only the param reorder, then the full file).
- **Check that a regression test guards a fix:** temporarily revert the fix and confirm the test fails, then restore.


## 10. Open items

- Find a design without `MaybeChild` and without the member + extension method pairs of `child <--` / `child.maybe <--`, keeping every v17 mixed-type case (§4.5, design goals). Two design reviews didn't find one (§8.5).
- Report the Scala 3 overload problem (§7.14)? Draft in `wip/scala3-overload-repro/ISSUE.md`.
- Docs (`website/docs/documentation.md`): the "Optional children" section only mentions `Option` in `child.maybe <--`, not `js.UndefOr` or `RenderableOpt` types ("Rendering Custom Collections" covers them).
- Document how a user's `RenderableText` / `RenderableNode` for a whole collection or `Option` interacts with Laminar (ignored for static children, §5.2, §4.4).
- Generalize `CollectionCommand.ReplaceAll` to any `RenderableSeq` collection? (§2)
- `Splittable` for `scala.Array` in Airstream, and the docs claim about `split` with `scala.Array` (§2).
- Explain the package-object import-style difference (§6.6).
- Move the built-in `CompositeValueMapper` instances from `CompositeValueMapper.Implicits` to the companion object (§1 rules)? Not done.
- Compile-time effect of the param reorder and of the three-level layout: not measured.
- Two user conversions of the §6.3 shape recursing into each other: untested.
