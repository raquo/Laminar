# Implicits: Laminar's conversions and typeclasses, and Scala 2 vs 3 resolution

How Laminar's implicit conversions and typeclass instances are laid out and why, plus general findings about implicit resolution in Scala 2.13 and 3, so that the next implicits problem doesn't start from scratch. Most of this came from making `scala.Array` and other invariant collections work everywhere Laminar accepts a `Seq`, and from reviewing how `Option` is treated as a collection.

**Evidence labels** used throughout:

- **Confirmed**: reproduced by compiling / running code, the outcome is a fact.
- **Inferred**: an explanation consistent with all experiments, but the compiler internals were not checked.
- **Speculation**: a plausible guess with weak or no direct evidence.
- **Unexplained**: observed, but no explanation found.

"v17" means Laminar v17.2.1. "master" means `fc76a3c7`, the last commit before the array work. Some early checks used master as a stand-in for v17, because its `seqToSetter` / `seqToModifier` / `componentSeqToInserter` have v17's shapes. Later probes (§4, §5.2) ran against the actual `v17.2.1` tag.

**Always check implicits changes on Scala 2.13 too.** Most problems below were 2.13-only (§6, §9).


## 1. Layout of `Implicits.scala`

`src/main/scala/com/raquo/laminar/api/Implicits.scala` has three priority levels (§7.1), highest first:

| Trait | Conversions |
|---|---|
| `Implicits` | v17's exact `seqToSetter(Collection[Setter[El]])` (+ unrelated syntax implicits) |
| `Implicits.LowPriorityImplicits` | `textToTextNode`, `componentToNode`, `setterSubtypeSeqToSetter[Collection[_], S <: Setter[El], El]`, `seqToModifier` |
| `Implicits.LowestPriorityImplicits` | `componentToInserter`, `componentSeqToInserter` |

Why each conversion is where it is:

- **Exact `seqToSetter` above `setterSubtypeSeqToSetter`:** in Scala 2 the two are ambiguous for collections whose element type is exactly `Setter[X]`, e.g. `List(cls("a"), title("t"))` (§7.6). Priority resolves that.
- **Exact `seqToSetter` must exist at all:** Scala 2 needs it to pick an `Array.apply` overload for inline `Array(...)` literals of non-setters, e.g. `div(Array("a", "b"))` (§6.7).
- **`setterSubtypeSeqToSetter` with `seqToModifier`:** the former is more specific, but would only tie with the latter from a lower trait (§7.2). It makes invariant collections of one setter type (e.g. `Array[CompositeKeySetter[...]]`) usable where a `Setter` is required.
- **`textToTextNode` / `componentToNode` with `seqToModifier`:** for a collection that also has its own `RenderableText` / `RenderableNode`, `seqToModifier` must win on specificity, as in v17. In a higher trait they'd be ambiguous with it (§5.2).
- **Inserters lowest:** they're only for contexts that require an `Inserter` (`onMountInsert`, Web Component slots), and are more expensive than plain modifiers. They need their own trait: moving them to `object Inserter` breaks Scala 2 (§8.4).

Rules, all following from §6 and §7:

- Put cheap, discriminating params (`RenderableCollection`, `RenderableNode`, `RenderableText`, …) first, and conversion-typed params (`A => X`) last (§6.3).
- Generic fallback typeclass instances belong in the typeclass's companion object, not in an imported implicits trait (§7.7). Exception: the built-in `CompositeValueMapper` instances live in the imported `CompositeValueMapper.Implicits`, so e.g. a user's mapper in the companion of their own `Seq[String]` subtype would be shadowed by `StringSeqValueMapper` (Inferred, niche, §10).
- Typeclasses that users may need to implement have `@implicitNotFound` messages that say how: `RenderableCollection`, `RenderableSeq`, `RenderableNode`, `RenderableText`, `RenderableInserter`.
- Laminar's wildcard imports (`import com.raquo.laminar.api._`, `import com.raquo.laminar.api.L._`) may not be compatible with additional imports of the same implicits by name, e.g. `import com.raquo.laminar.api.L.textToTextNode` in an enclosing scope. In Scala 2, the two imports can make the name ambiguous, which silently disables that implicit, and other conversions then fail in confusing ways (§6.8). Keep this in mind for tests, docs examples, and user reports of 2.13-only errors.
- Avoid overloading `<--` (and similar user-facing methods). Overloads add noise to compiler error messages for wrong types (§6.5). Prefer one generic method with typeclass params, and handle special cases through the typeclasses.

**Which conversion wins is observable at runtime (Confirmed).** `val m: Modifier[Div] = List(cls("a"), href("b"))` is a `Setter` at runtime when a setter conversion wins, and a plain `Modifier` when `seqToModifier` wins. The static type is always the expected type, so users can only observe this with runtime type tests (`case s: Setter[_]`). Nothing in Laminar's `src/main` does such type tests on setters. The author's intent: collections of setters should combine into a `Setter`.

| Modifier expected, collection of setters | v17 / master | Now |
|---|---|---|
| `List` / `Array` of mixed setter types (element type exactly `Setter[X]`) | `Setter` | `Setter` |
| `List` of one setter type (covariant) | `Setter` | `Setter` |
| `Array` / `js.Array` / … of one setter type (invariant) | `Modifier` | `Setter` |

**Users' own collection conversions** (conversion param first, §6.3) compile under both import styles on both Scala versions. v17 diverged on 2.13. **Hazard (2.13):** a named import of a Laminar conversion (e.g. `import com.raquo.laminar.api.L.textToTextNode`) in an outer scope, plus a wildcard `import api._` in an inner one, disables that conversion as an implicit (§6.8).

**Source / binary compatibility vs v17:** `seqToModifier`'s implicit params swapped order, `textToTextNode`, `componentToNode`, `seqToModifier` moved to `Implicits.LowPriorityImplicits`, and the inserter conversions to `Implicits.LowestPriorityImplicits`. This only breaks code that names these conversions through the traits, or passes implicit args by hand. Fine for 18.0.0.

**Tests** guarding all of this, cross-compiled unless noted:

- `ArrayCollectionsSpec`: all array contexts, incl. inline `Array(...)` literals (also nested and mixed with binders), mixed setter types, runtime `Setter` checks (and that collections of non-setters stay plain modifiers), composite keys (§3), and one test per invariant collection type (`scala.Array`, `js.Array`, `ew.JsArray`, `ew.JsVector`) through a shared helper, so that this isn't seen as a `scala.Array`-only issue.
- `ApiImportCollectionsSpec`: the same basics under `import com.raquo.laminar.api._` (§6.6).
- `UserCollectionConversionSpec`: users' own conversions under both import styles (§6.3), whole-collection `RenderableNode` / `RenderableText` instances (§5.2), and a user's `RenderableText[Option[Int]]` (§4.4).
- `OptionCollectionsSpec`: `Option` and `js.UndefOr` as collections: static children, setters (incl. runtime `Setter` type), `onMountInsert`, and that `children <--` rejects them (§4).


## 2. Collections: `RenderableCollection` and `RenderableSeq`

Every Laminar API that accepts a collection is generic in `Collection[_]` and takes an implicit typeclass instance for it:

- `RenderableCollection[-Collection[_]]` (`src/main/scala/com/raquo/laminar/modifiers/RenderableCollection.scala`): required by static contexts. Has `toSeq` and `foreach`.
- `RenderableSeq[-Collection[_]] extends RenderableCollection[Collection]`, with no extra methods: required by `children <--` only. It marks collections that are sequences of children, as opposed to `Option` / `js.UndefOr` (§4.3).

Built-in instances, all in `object RenderableCollection` (§7.8):

- `RenderableSeq`: `collection.Seq`, `scala.Array`, `js.Array`, `ew.JsArray`, `ew.JsVector`, `laminar.Seq`.
- Only `RenderableCollection`: `Option`, `js.UndefOr` (§4).

Both are contravariant, so the `collection.Seq` instance also serves `List`, `Vector`, etc.

| Feature | Code | Requires | Uses |
|---|---|---|---|
| `div(collection)` | `seqToModifier` | `RenderableCollection` | `foreach` |
| `val s: Setter[Div] = collection` | `seqToSetter`, `setterSubtypeSeqToSetter` | `RenderableCollection` | `foreach` |
| `onMountInsert`, slots | `componentSeqToInserter` → `SlottableChildrenInserter` | `RenderableCollection` | `toSeq` |
| `children <-- ...` | `ChildrenInserter` | `RenderableSeq` | `toSeq` |

So users can support their own collection types by defining a `RenderableSeq` instance, no conversions needed (§5.1). For option-like types, which hold at most one item, they define a plain `RenderableCollection` instance instead, which `children <--` doesn't accept. The docs explain both. The docs' "Rendering Custom Collections" section in `website/docs/documentation.md` says so.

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

**Decision (2026-12-07):** `children <--` doesn't accept `Option` / `js.UndefOr`. `child.maybe <--` is the way to render an optional child. `Option` / `js.UndefOr` have `RenderableCollection` instances but not `RenderableSeq` ones, and `children <--` requires `RenderableSeq` (§2). This needs no `<--` overloads (§6.5). Its `@implicitNotFound` message points to `child.maybe <--`. Other contexts (`div(option)`, `onMountInsert`, slots, setters) keep accepting them. This never shipped in a release: v17 didn't accept it, and v18 milestones only did as a side effect of §4.2. Other alternatives: §8.3.

**Planned:** `child.maybe <--` and `text.maybe <--` accepting `js.UndefOr` too: §4.5.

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


### 4.5. Planned: `js.UndefOr` in `child.maybe <--` / `text.maybe <--`

Today these only accept `Source[Option[...]]`. Probes (2026-12-07, both Scala versions, **Confirmed**):

- **A higher-kinded `RenderableOpt[O[_]]` with `Source[O[C]]` doesn't work for `js.UndefOr`** unless the type is literally spelled `js.UndefOr[X]`. On Scala 3 the common `if (...) js.defined(x) else js.undefined` infers `Unit | X`, from which `O` can't be inferred. On 2.13, a type spelled `X | Unit` unifies `O` with `X | *`.
- **What works:** an invariant typeclass over the whole source type, with the payload typeclass folded in, and one `<--` method:
  - `trait MaybeNode[A]`, with `implicit def option[O, I](implicit ev: O <:< Option[I], rn: RenderableNode[I]): MaybeNode[O]` in its companion.
  - Version-specific `undefOr[A, I](implicit ev: A <:< js.UndefOr[I], rn: RenderableNode[I]): MaybeNode[A]`. Scala 3 needs the bound `A >: Unit`, because there a plain `X` is a `js.UndefOr[X]`. On 2.13, `js.|` is a class, so no bound is needed.
  - `def <--[A](source: Source[A])(implicit m: MaybeNode[A])`.
  - Accepted: `Option`, `Some`, `None`, `js.UndefOr`, `js.undefined`, `Unit | X` from if / else, components. Rejected with the `@implicitNotFound` message: plain `X`, `List`, payloads without a `RenderableNode`.
  - It must be invariant: a contravariant version on Scala 3 widened `A` to `X | Unit` and accepted plain `X`.
- **Worse alternative:** a generic `RenderableOpt[A] { type Item }` plus a separate `RenderableNode[Item]` param. Its errors name the type variable (`RenderableNode[C] not found`), and 2.13 rejects `Val(None)` / `Val(js.undefined)`.
- Such typeclasses aren't higher-kinded, so they can't extend `RenderableCollection`. `Option` / `js.UndefOr` would have one instance in each family.
- **Static contexts can't accept `X | Unit`** (e.g. `div(x)` where `x` is inferred as `Unit | Div`), on either version. That needs a conversion from any type `A` guarded by an implicit, which risks §6.3 on 2.13. Workaround: annotate the value as `js.UndefOr[Div]`.

Related, same probe: making `child <--` a single generic method (dropping the `Source[ChildNode.Base]` overload and `RichChildReceiver`) gives Scala 3 the `RenderableNode` `@implicitNotFound` message, instead of "Required: ChildNode[Node]". 2.13 already shows it. `RichChildrenReceiver` has a single method, so it can be folded into `object ChildrenReceiver`.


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

**Confirmed:** overloading a method like `children <--` turns errors for wrong argument types (e.g. `children <-- Val(1)`) into long "None of the overloaded alternatives …" (Scala 3) / "overloaded method <-- with alternatives … cannot be applied" (2.13) errors that list every alternative, instead of a short type mismatch or a custom `@implicitNotFound` message. **Policy:** we prefer to avoid overloads of `<--`, to keep compiler error messages free of this noise. `2665c08e` removed `children <--`'s `Source[Seq[ChildNode.Base]]` overload partly for this reason. Overload resolution also happens before implicit search, so an overload that matches more specifically is chosen even if its implicits then fail. Not Scala 2-specific.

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

**When it happens (Inferred):** the named import and the wildcard import must bind the name to _different_ symbols. `api.textToTextNode` and `L.textToTextNode` are the same method (inherited from `LowPriorityImplicits`), but reached through different prefixes (`api`'s package object vs `L`), so `import api._` plus `import L.textToTextNode` conflict. In the same file, the test with `import L._` plus the file-level `import L.textToTextNode` compiled, presumably because both bind the same member `L.textToTextNode`. Not checked: other combinations, e.g. a named import from `api` with `import L._`.

**Lesson:** Laminar's wildcard imports may not be compatible with additional imports of implicits by name (§1 rules). Before blaming a layout for a 2.13-only failure, check the failing file's imports. In tests, import Laminar conversions by name only in the narrowest scope that needs them, or not at all.

## 7. Priority, specificity, and scope (both Scala versions)

### 7.1. Priority comes from the owner trait

Implicits defined in a trait take precedence over those inherited from its parent traits. Laminar uses this: `trait Implicits extends ImplicitsPlatformSpecific with Implicits.LowPriorityImplicits with CompositeValueMapper.Implicits`, and `LowPriorityImplicits extends LowestPriorityImplicits`. **Confirmed:** in Scala 2, an object can't extend a trait nested in itself (`object X extends X.LowPriority` is an "illegal cyclic reference"); put such a trait outside the object.

### 7.2. Priority and specificity are weighed together

**Inferred** from the spec and consistent with all experiments: when two candidates apply, each gets a point for being "as specific as" the other (by parameter types) and a point for its owner deriving from the other's owner. The one with more points wins; a tie is ambiguous. Consequences, all **Confirmed** by experiment:

- A more specific candidate in a _lower_-priority trait ties with a less specific one in a higher-priority trait, which is ambiguous. E.g. `setterSubtypeSeqToSetter` in a lower trait than `seqToModifier`; `seqToModifier` in a lower trait than `componentToNode` (§5.2).
- Two candidates that are mutually "as specific" in the same trait are ambiguous; putting one in a lower-priority trait resolves it.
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


## 8. Decision log

### 8.1. `seqToSetter` for invariant collections of setter subtypes

Goal: `val s: Setter[Div] = Array(cls("a"))` and `onMountSet(_ => Array(cls("a")))` should compile. Neither Scala version could do this in v17. All outcomes Confirmed.

| # | `seqToSetter` variant(s) | Placement | Scala 3 | Scala 2.13 |
|---|---|---|---|---|
| 0 | v17: exact `Collection[Setter[El]]` | `Implicits` | Arrays of subtypes as `Setter` don't compile | Same |
| 1 | `Collection[A]` + `A => Setter[El]` | `Implicits` | Ambiguous with `seqToModifier` | Not tried |
| 2 | Same, conversion param first | `LowPriorityImplicits` | OK | Divergence under `api._` import (§6.3, §6.6) |
| 3 | Same, `RenderableSeq` first | `LowPriorityImplicits` | OK, but result is `Modifier` in Modifier contexts (§1) | Inline `Array(...)` literals break (§6.7) |
| 4 | Bound: `Collection[S]`, `S <: Setter[El]`, `El` or `S` first | `Implicits` | Compiles | Inline `Array(...)` literals break (§6.7) |
| 5 | Bound | `LowPriorityImplicits` | Not tried alone | Inline literals break; ambiguous in `WhenSpec` |
| 6 | Exact (0) + bound (4) | Both in `Implicits` | All tests pass | Mixed setter types ambiguous (§7.6), incl. v17 code like `div(List(cls("a"), title("t")))` |
| 7 | Exact (0) + bound (4) | Exact in `Implicits`, bound in `LowPriorityImplicits` above `seqToModifier` | Bound ambiguous with `seqToModifier` (§7.2) | Same |
| 8 (A) | Exact (0) + bound (4) | Exact in `Implicits`; bound + `seqToModifier` in `LowPriorityImplicits`; inserters in `LowestPriorityImplicits` | All tests pass | All tests pass. Whole-collection renderables ambiguous (§5.2) |
| 9 (B) | Same as 8, plus `textToTextNode` + `componentToNode` moved to `LowPriorityImplicits` | §1 | All tests pass | All tests pass |
| 10 | Wildcard: `Collection[_ <: Setter[El]]`, replacing both | `Implicits` | ✗ E043 "unreducible application of higher-kinded type Collection to wildcard arguments" | All tests pass, incl. inline literals and mixed setter types |

Variants 8 and 9 were first validated in a minimal repro (§9) on both Scala versions, including runtime types, before being applied to Laminar. Variant 10 was checked by the review session (2026-12-07); it would be the simplest option if Scala 3 accepted it. An earlier note that variant 9 diverges under `import api._` on 2.13 was the §6.8 artifact.

### 8.2. Layout A vs B

**Decision (2026-12-07): layout B (§1), for now.** The two differ only in whether `textToTextNode` / `componentToNode` are in `Implicits` (A) or in `LowPriorityImplicits` with `seqToModifier` (B). Confirmed trade-offs:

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

## 9. Experimental techniques that worked

- **Check imports first:** a 2.13-only failure in one test file may come from that file's own imports (§6.8). Try the same code in a fresh file.
- **Probes:** small objects / specs in `src/test/scala/com/raquo/laminar/probe/` (shared, so both Scala versions compile them), deleted afterwards along with their class files in `target/scala-*/test-classes/com/raquo/laminar/probe`.
- **Running 2.13:** `sbt -batch -Dsbt.color=false "++2.13" "Test/compile"` (or `"test"`). The default is Scala 3. `notes/Testing.md` says not to run the Scala 2 suite routinely, but implicits changes must be checked on 2.13: most of the problems above were 2.13-only.
- **Minimal repro outside Laminar:** a few files with stand-in `Modifier` / `Setter` / `RenderableSeq` / `RenderableText` traits and copies of the conversions under test, compiled with `scala-cli compile --server=false -S 2.13.18 ...` (or `-S 3.3.6`). Seconds per run instead of minutes, and both Scala versions. Make each conversion return a distinct class to see which one won at runtime (`scala-cli run`).
- **Trace implicit search:** `scala-cli compile ... -O -Ytyper-debug` in a minimal repro, then grep the log for `searching for adaptation to pt=` and `search #N] success`. Give every `def` an explicit result type, otherwise `-Ytyper-debug` can crash with a cyclic reference.
- **Reveal an inferred type:** assign to a wrongly typed val, e.g. `val check: Int = f("b")`, and read the error.
- **Find the culprit implicit:** hide one at a time with import selectors, e.g. `import com.raquo.laminar.api.{seqToSetter => _, _}`.
- **Check which instance was chosen:** `assert(implicitly[CompositeValueMapper[List[String]]] eq StringSeqValueMapper)`, or give a test instance a recognizable output. For inserters, the rendered DOM shape tells them apart (e.g. `child.maybe` leaves one sentinel, `ChildrenInserter` two).
- **Compare error messages:** compile a throwaway file with the wrong-typed calls on both versions, before and after a change.
- **Compare against older code:** `git clone --local . <scratch-dir>` and symlink `node_modules`. `git worktree` doesn't work: the build's git-based versioning fails with "Bare Repository has neither a working tree, nor an index". In the clone, `git checkout --detach v17.2.1` (after `git reset --hard` and `git clean -fd -e node_modules`) to test the real v17. v17's `L` doesn't export `RenderableText`, import it from `com.raquo.laminar.modifiers`. A clean clone is also good for prototyping without touching the working tree. Copy uncommitted files into it to probe the current state, e.g. when another sbt may be running in the main folder.
- **Probe many cases where some don't compile:** one case per line, compile, comment out the lines that errored (recording the error), then run the rest. This gives a full compiles / runtime-output matrix per version in two builds. For compile-time-only checks, ScalaTest's `assertTypeError` / `assertCompiles` work on both versions (but don't see errors from phases after typer, like `@compileTimeOnly`).
- **Bisect a change:** apply parts of the diff to the clone one at a time (e.g. only the param reorder, then the full file).
- **Check that a regression test guards a fix:** temporarily revert the fix and confirm the test fails, then restore.


## 10. Open items

- `js.UndefOr` in `child.maybe <--` / `text.maybe <--`, and single-method `child <--` / `children <--` (§4.5).
- Document how a user's `RenderableText` / `RenderableNode` for a whole collection or `Option` interacts with Laminar (ignored for static children, §5.2, §4.4).
- Generalize `CollectionCommand.ReplaceAll` to any `RenderableSeq` collection? (§2)
- `Splittable` for `scala.Array` in Airstream, and the docs claim about `split` with `scala.Array` (§2).
- Explain the package-object import-style difference (§6.6).
- Move the built-in `CompositeValueMapper` instances from `CompositeValueMapper.Implicits` to the companion object (§1 rules)? Not done.
- Compile-time effect of the param reorder and of the three-level layout: not measured.
- Two user conversions of the §6.3 shape recursing into each other: untested.
