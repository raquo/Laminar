package com.raquo.laminar.receivers

import com.raquo.airstream.core.Source
import com.raquo.laminar.inserters.{ChildInserter, ChildTextInserter, DynamicInserter}
import com.raquo.laminar.modifiers.{RenderableNode, RenderableOpt, RenderableText}
import com.raquo.laminar.nodes.{CommentNode, TextNode}

import scala.scalajs.js

object ChildTextOptionReceiver {

  /** `text.maybe <-- source`, where `source` emits `Option`-s, `js.UndefOr`-s,
    * or values of another type with a [[com.raquo.laminar.modifiers.RenderableOpt]]
    * instance, of values with a `RenderableText` instance.
    */
  def <--[Opt[_], TextLike](
    textSource: Source[Opt[TextLike]]
  )(implicit
    renderableOpt: RenderableOpt[Opt],
    renderableText: RenderableText[TextLike]
  ): DynamicInserter = {
    if (renderableText == RenderableText.textNodeRenderable) {
      // #Note: Special case: since we already have TextNode-s, using them in ChildTextInserter would be
      //  inefficient, so we redirect this case to ChildInserter (child <-- textSource) instead.
      // #Note: this is also relevant for correctness: if textSource gives us TextNode-s, that means
      //  something else external to this inserter might have references to them, meaning that such nodes
      //  can be stolen. `ChildTextInserter.option` uses simpler logic in some branches that assumes that
      //  its text nodes can't be stolen – if we were to make it use externally created TextNode-s without
      //  adjusting its logic correspondingly, this could cause a bug.
      //  We have a test for stealing externally provided TextNode-s from text <--.
      // #TODO[Perf] Test performance vs regular `text <--`, see if we need to improve this.
      lazy val emptyNode = new CommentNode("")
      // Renders empty values as `emptyNode` without an intermediate `map` observable.
      val maybeTextNodeRenderable = RenderableNode[Opt[TextLike]] { maybeTextNode =>
        val maybeValue = renderableOpt.toJsUndefOr(maybeTextNode)
        if (maybeValue.isEmpty) {
          emptyNode
        } else {
          maybeValue.get.asInstanceOf[TextNode] // #Safe because `textNodeRenderable` only applies if `TextLike` is `TextNode`.
        }
      }
      ChildInserter(
        childSource = textSource.toObservable,
        renderable = maybeTextNodeRenderable,
        initialSlotName = js.undefined
      )
    } else {
      ChildTextInserter.option(
        textSource.toObservable,
        renderableOpt,
        renderableText
      )
    }
  }
}
