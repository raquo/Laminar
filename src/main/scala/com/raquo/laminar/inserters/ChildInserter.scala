package com.raquo.laminar.inserters

import com.raquo.airstream.core.Observable
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.modifiers.RenderableNode
import com.raquo.laminar.nodes.ChildNode

import scala.scalajs.js
import scala.scalajs.js.|

object ChildInserter {

  def apply[Component](
    childSource: Observable[Component],
    renderable: RenderableNode[Component],
    initialSlotName: String | Unit
  ): DynamicInserter = {
    DynamicInserter(
      insertFn = (ctx, owner) => {
        var maybeLastSeenChild: js.UndefOr[ChildNode.Base] = js.undefined
        childSource.foreach { newComponent =>
          val newChildNode = renderable.asNode(newComponent)
          switchToChild(
            maybeLastSeenChild = maybeLastSeenChild,
            newChildNodeOpt = newChildNode,
            ctx = ctx,
            slotName = ctx.currentSlotName
          )
          maybeLastSeenChild = newChildNode
        }(using owner)
      },
      slotName = initialSlotName
    )
  }

  def switchToChild(
    maybeLastSeenChild: ChildNode.Base | Unit,
    newChildNodeOpt: ChildNode.Base | Unit,
    ctx: InsertContext,
    slotName: String | Unit
  ): Unit = {
    // In every case the outgoing node(s) unmount BEFORE the incoming one mounts, so a `child <--`
    // swap has a single, predictable lifecycle ordering regardless of what it's switching from.
    newChildNodeOpt.fold {
      // Nothing to render – just clean up whatever was there before.
      ctx.removeAllContent(nextInserterType = InserterType.SimpleType)
    } { newChildNode =>
      maybeLastSeenChild
        .filter { prev =>
          // Assert that the prev child node is still there, and was not stolen by someone else.
          // Even if it's in the same place in the DOM, if someone else moved it e.g. using
          // .amend(), it is now outside of the purview of this inserter, and should be left alone.
          // Note: nextSibling could be null
          prev.ref == ctx.sentinelNode.ref.nextSibling && ctx.isOwnContent(prev)
        }
        .fold {
          // Anything that does exist in the DOM, is not ours. Clean it up first.
          // The previous content may already contain `newChildNode` (even nested inside
          // one of its dynamic items) – if so, it's left in place, not unmounted.
          ctx.removeAllContent(keepItem = newChildNode, nextInserterType = InserterType.SimpleType)
          // Render the new child (or move it into place, if it was retained above)
          DomApi.insertChildAfter(
            parent = ctx.currentParentNode,
            owner = ctx.sentinelNode,
            newChild = newChildNode,
            referenceChildRef = ctx.sentinelNode.ref,
            slotName = slotName
          )
          ()
        } { lastSeenChild =>
          // We found the last seen child where we left it in the DOM. Replace it with the new child.
          // #Note: auto-distinction inside (`replaceChild` is a no-op if the nodes are equal)
          DomApi.replaceChild(
            parent = ctx.currentParentNode,
            owner = ctx.sentinelNode,
            oldChild = lastSeenChild,
            newChild = newChildNode,
            slotName = slotName
          )
          // Clear any other stale tracked nodes.
          // Usually there are none, There could be some if switching
          // from a multi-node inserter like `children <--` to `child <--`.
          // #TODO - would be nice if we could remove those before inserting the new node...
          ctx.removeAllContent(keepItem = newChildNode, nextInserterType = InserterType.SimpleType)
        }
    }
  }

}
