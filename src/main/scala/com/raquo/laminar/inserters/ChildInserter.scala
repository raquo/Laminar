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
          val hasSwitched = switchToChild(
            maybeLastSeenChild = maybeLastSeenChild,
            newChildNodeOpt = newChildNode,
            ctx = ctx,
            slotName = ctx.currentSlotName
          )
          // If the DOM refused the new child, we may still have the last seen one.
          if (hasSwitched) {
            maybeLastSeenChild = newChildNode
          }
        }(using owner)
      },
      slotName = initialSlotName
    )
  }

  /** @return false if the DOM refused the new child. If it refused to replace the last seen
    *         child, that child is kept, still mounted. Otherwise, the content is cleared.
    */
  def switchToChild(
    maybeLastSeenChild: ChildNode.Base | Unit,
    newChildNodeOpt: ChildNode.Base | Unit,
    ctx: InsertContext,
    slotName: String | Unit
  ): Boolean = {
    // In every case the outgoing node(s) unmount BEFORE the incoming one mounts, so a `child <--`
    // swap has a single, predictable lifecycle ordering regardless of what it's switching from.
    newChildNodeOpt.fold {
      // Nothing to render – just clean up whatever was there before.
      ctx.removeAllContent(nextInserterType = InserterType.SimpleType)
      true // hasSwitched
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
          ctx.removeAllContent(
            keepItem = newChildNode,
            nextInserterType = InserterType.SimpleType
          )
          // Render the new child (or move it into place, if it was retained above)
          DomApi.insertChildAfter(
            parent = ctx.currentParentNode,
            owner = ctx.sentinelNode,
            newChild = newChildNode,
            referenceChildRef = ctx.sentinelNode.ref,
            slotName = slotName
          )
        } { lastSeenChild =>
          // We found the last seen child where we left it in the DOM. Replace it with the new child.
          // A no-op that returns true if it's the same node.
          val hasSwitched = DomApi.replaceChild(
            parent = ctx.currentParentNode,
            owner = ctx.sentinelNode,
            oldChild = lastSeenChild,
            newChild = newChildNode,
            slotName = slotName
          )
          // Remove any other stale tracked nodes, keeping the new child, unless the DOM refused it,
          // in which case we keep our current content as it is. In practice there are none: we only
          // get here after this subscription's own previous emission, which left one tracked node,
          // the one just replaced. Content of other inserter types is cleared in the branch above.
          // So this call only updates `contentMap` to track the new child instead of the old one.
          // We're being overly defensive here.
          if (hasSwitched) {
            ctx.removeAllContent(
              keepItem = newChildNode,
              nextInserterType = InserterType.SimpleType
            )
          }
          hasSwitched
        }
    }
  }

}
