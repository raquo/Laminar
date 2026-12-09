package com.raquo.laminar.modifiers

import com.raquo.laminar.nodes.ChildNode

import scala.scalajs.js
import scala.scalajs.js.|

/** An optional child node, converted from an inline optional value passed to
  * `child.maybe <--`. You don't create these yourself.
  *
  * The `child.maybe <--` member method's parameter gives each inline value an expected
  * type, so the compiler converts each value separately, using the conversions below:
  * {{{
  * // Inline values: converted to `MaybeChild` (`Option`-s only on Scala 2;
  * // on Scala 3 they match the member's `Option[ChildNode.Base]` directly)
  * child.maybe <-- stream.map(i => if (i > 0) js.defined(div()) else js.undefined)
  * child.maybe <-- stream.map(i => if (i > 0) Some(Comp(i)) else None)
  * child.maybe <-- Val(Just(div()))
  *
  * // Typed sources: never converted
  * val maybeDivs: Signal[Option[Div]] = ???
  * val maybeComps: EventStream[js.UndefOr[Comp]] = ???
  * child.maybe <-- maybeDivs // the member method
  * child.maybe <-- maybeComps // the generic extension method
  * }}}
  *
  * These conversions are very broad, so they live in the companion of this dedicated
  * class: the compiler only looks there when it expects a `MaybeChild`, i.e. in
  * `child.maybe <--`'s parameter. They never apply in unrelated code, e.g.
  * `maybeDiv.filter(...)` or `val x: Option[ChildNode.Base] = Just(div())`.
  *
  * They return `child.maybe <--`'s element type, which on Scala 2 is not a supertype
  * of `MaybeChild` (`js.|` is not a real union there).
  */
final class MaybeChild(val maybeNode: js.UndefOr[ChildNode.Base])

object MaybeChild {

  /** Without this, on Scala 3, `Just(textNode)` is ambiguous: a `TextNode` converts
    * to a node via both Laminar's `textToTextNode` and `componentToNode`.
    */
  implicit def fromRenderableOptOfNode[Opt[_], A <: ChildNode.Base](
    value: Opt[A]
  )(implicit
    renderableOpt: RenderableOpt[Opt]
  ): Option[ChildNode.Base] | MaybeChild = {
    val maybeChild = new MaybeChild(renderableOpt.toJsUndefOr(value))
    maybeChild // Scala 2: converted by `js.|.from`
  }

  implicit def fromRenderableOpt[Opt[_], A](
    value: Opt[A]
  )(implicit
    renderableOpt: RenderableOpt[Opt],
    toNode: A => ChildNode.Base
  ): Option[ChildNode.Base] | MaybeChild = {
    val maybeChild = new MaybeChild(renderableOpt.toJsUndefOr(value).map(toNode))
    maybeChild // Scala 2: converted by `js.|.from`
  }
}
