package com.raquo.laminar.receivers

import com.raquo.airstream.core.Source
import com.raquo.laminar.inserters.{ChildInserter, DynamicInserter}
import com.raquo.laminar.modifiers.RenderableNode
import com.raquo.laminar.nodes.ChildNode

import scala.scalajs.js

object ChildReceiver {

  val maybe: ChildOptionReceiver.type = ChildOptionReceiver

  // Decided not to deprecate for now. Seems unnecessarily disruptive. Some users might prefer to keep everything under `child.`
  // @deprecated("Use `text` instead of `child.text`", "18.0.0-M1")
  val text: ChildTextReceiver.type = ChildTextReceiver

  // The compiler tries this member before the generic extension method below.
  //  Its expected type lets implicit conversions to ChildNode.Base (Laminar's or the
  //  user's) apply to each value, so a source can mix types, e.g.
  //  `stream.map(i => if (i > 0) div() else "")`.
  def <--(childSource: Source[ChildNode.Base]): DynamicInserter = {
    ChildInserter(
      childSource = childSource.toObservable,
      renderable = RenderableNode.nodeRenderable,
      initialSlotName = js.undefined
    )
  }

  implicit class RichChildReceiver(private val self: ChildReceiver.type) extends AnyVal {

    def <--[Component](
      childSource: Source[Component]
    )(implicit
      renderable: RenderableNode[Component]
    ): DynamicInserter = {
      ChildInserter(
        childSource = childSource.toObservable,
        renderable = renderable,
        initialSlotName = js.undefined
      )
    }

    // #TODO[Scala,Ergonomics] If user provides Source[A] for which
    //  RenderableNode[A] does not exist, Scala 3 doesn't show the nice
    //  @implicitNotFound message, it only says that A is not ChildNode.Base.
    //  Removing the member `<--` above fixes that, but breaks mixed-type sources.

  }

}
