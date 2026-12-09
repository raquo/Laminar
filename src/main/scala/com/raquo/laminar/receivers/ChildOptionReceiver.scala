package com.raquo.laminar.receivers

import com.raquo.airstream.core.Source
import com.raquo.laminar.inserters.{ChildInserter, DynamicInserter}
import com.raquo.laminar.modifiers.{MaybeChild, RenderableNode, RenderableOpt}
import com.raquo.laminar.nodes.{ChildNode, CommentNode}

import scala.scalajs.js
import scala.scalajs.js.|

object ChildOptionReceiver {

  /** Tried before the generic extension method below. Its expected type lets each
    * value of an inline source convert separately, e.g. `Some(component)`,
    * `Some("text")`, or, via [[MaybeChild]], `js.defined(div())` and `Just(div())`.
    *
    * `|` is `js.|`: a real union on Scala 3. There, `Option[ChildNode.Base]` must be part
    * of the type, otherwise sources like `Signal.fromFuture(future)` fail to compile
    * instead of falling back to the extension method.
    */
  def <--(
    maybeChildSource: Source[Option[ChildNode.Base] | MaybeChild]
  ): DynamicInserter = {
    lazy val emptyNode = new CommentNode("")
    ChildInserter(
      childSource = maybeChildSource.toObservable,
      renderable = RenderableNode[Option[ChildNode.Base] | MaybeChild] { value =>
        // Upcast: on Scala 2, `js.|` is a trait unrelated to its members' types.
        (value: Any) match {
          case maybeChild: MaybeChild => maybeChild.maybeNode.getOrElse(emptyNode)
          // Safe: the param type admits no other `Option`.
          case maybeNode: Option[ChildNode.Base @unchecked] => maybeNode.getOrElse(emptyNode)
        }
      },
      initialSlotName = js.undefined
    )
  }

  implicit class RichChildOptionReceiver(private val self: ChildOptionReceiver.type) extends AnyVal {

    /** `child.maybe <-- source`, where `source` emits `Option`-s, `js.UndefOr`-s,
      * or values of another type with a [[com.raquo.laminar.modifiers.RenderableOpt]]
      * instance, of components with a `RenderableNode` instance.
      */
    def <--[Opt[_], C](
      maybeChildSource: Source[Opt[C]]
    )(implicit
      renderableOpt: RenderableOpt[Opt],
      renderableNode: RenderableNode[C]
    ): DynamicInserter = {
      lazy val emptyNode = new CommentNode("")
      // Renders empty values as `emptyNode` without an intermediate `map` observable.
      val maybeChildRenderable = RenderableNode[Opt[C]] { maybeChild =>
        val maybeComponent = renderableOpt.toJsUndefOr(maybeChild)
        if (maybeComponent.isEmpty) {
          emptyNode
        } else {
          renderableNode.asNode(maybeComponent.get)
        }
      }
      ChildInserter(
        childSource = maybeChildSource.toObservable,
        renderable = maybeChildRenderable,
        initialSlotName = js.undefined
      )
    }
  }
}
