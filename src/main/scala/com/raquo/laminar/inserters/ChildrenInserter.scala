package com.raquo.laminar.inserters

import com.raquo.airstream.core.Observable
import com.raquo.ew.JsMap
import com.raquo.laminar
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.modifiers.{RenderableInserter, RenderableSeq}
import com.raquo.laminar.nodes.{ChildNode, ReactiveElement, SentinelNode}
import org.scalajs.dom

import scala.collection.immutable
import scala.scalajs.js.|

object ChildrenInserter {

  @deprecated("`Child` type alias is deprecated. Use ChildNode.Base", "15.0.0-M6")
  type Child = ChildNode.Base

  @deprecated("`Children`type alias is deprecated. Use immutable.Seq[ChildNode.Base]", "15.0.0-M6")
  type Children = immutable.Seq[ChildNode.Base]

  def apply[Collection[_], Component](
    childrenSource: Observable[Collection[Component]],
    renderableSeq: RenderableSeq[Collection],
    renderableInserter: RenderableInserter[Component],
    initialSlotName: String | Unit
  ): DynamicInserter = {
    new DynamicInserter(
      insertFn = (ctx, owner) => {
        childrenSource.foreach { components =>
          switchToChildren(
            nextItems = renderableSeq.toSeq(components),
            renderable = renderableInserter,
            ctx = ctx,
            slotName = ctx.currentSlotName
          )
        }(using owner)
      },
      slotName = initialSlotName
    )
  }

  def switchToChildren[Component](
    nextItems: laminar.Seq[Component],
    renderable: RenderableInserter[Component],
    ctx: InsertContext,
    slotName: String | Unit
  ): Unit = {
    ctx.setNextInserterType(InserterType.ChildrenType)

    ctx.contentMap = updateChildren(
      nextItems = nextItems,
      renderable = renderable,
      prevContentMap = ctx.contentMap,
      listParentNode = ctx.currentParentNode,
      listSentinelNode = ctx.sentinelNode,
      listTrailingSentinelRef = ctx.trailingSentinelNodeOpt.map(_.ref),
      slotName = slotName
    )
  }

  /** Updates the DOM and returns new contentMap */
  private def updateChildren[Component](
    nextItems: laminar.Seq[Component],
    renderable: RenderableInserter[Component], // avoids the need to create intermediate collection from `nextItems`
    prevContentMap: JsMap[dom.Node, DiffableInserter],
    listParentNode: ReactiveElement.Base, // parent node of the children list
    listSentinelNode: SentinelNode, // sentinel node of the children list; owner of children nodes
    listTrailingSentinelRef: dom.Comment | Unit, // trailing sentinel marking the end of the list's content
    slotName: String | Unit
  ): JsMap[dom.Node, DiffableInserter] = {

    def isContentEnd(ref: dom.Node): Boolean =
      ref == null || listTrailingSentinelRef.contains(ref)

    // Build an efficiently searchable map of next inserters
    val nextInsertersMap = new JsMap[dom.Node, DiffableInserter]()
    nextItems.foreach { nextItem =>
      // Note that `SlottableChildrenInserter` inlines its contents into the map,
      // unlike all other inserters that add themselves to the map.
      renderable
        .asInserter(nextItem)
        .addToInsertersMap(nextInsertersMap)
    }

    // Iteration state
    var index: Int = 0
    var currentItemCount: Int = prevContentMap.size
    var afterRef: dom.Node = listSentinelNode.ref // last DOM node of the last placed item
    var prevItemRef: dom.Node = listSentinelNode.ref.nextSibling

    // Advance the cursor past the node at `prevItemRef`: remove it if we track it (adjusting the
    // count), otherwise report it as an external intruder and step over it – left in the DOM and
    // never part of `currentItemCount` (which starts at the tracked-node count).
    def removeOrSkipItemAtCursor(): Unit = {
      prevContentMap.get(prevItemRef).fold(ifEmpty = {
        DomApi.maybeReportDomError(
          s"Found unexpected node not tracked by Laminar: `${DomApi.debugNodeDescription(prevItemRef)}`"
        )
        prevItemRef = prevItemRef.nextSibling
      }) { prevInserter =>
        val nextPrevItemRef = prevInserter.lastNode.nextSibling
        // Keep the items nested inside prevInserter that the new list re-uses. They're left
        // just before the cursor, and are placed on their turn (prevInserter itself is never
        // in nextInsertersMap here).
        // @Note: DOM update
        prevInserter.removeFromDynamicList(
          parent = listParentNode,
          keepNestedItem = nextInsertersMap.has,
          newKeptItemOwner = listSentinelNode
        )
        prevItemRef = nextPrevItemRef
        currentItemCount -= 1
      }
    }

    // Map iteration preserves source order without converting the items again.
    nextInsertersMap.forEach { (nextInserter, _) =>
      val foundInserterInPrevMap: Boolean =
        prevContentMap.has(nextInserter.stableFirstNode)

      if (index >= currentItemCount) {
        // Overflow – we've consumed all previous items:
        // Just insert nextInserter at the cursor
        if (!foundInserterInPrevMap) {
          currentItemCount += 1
        }
        // @Note: DOM update
        nextInserter.addToDynamicList(
          parent = listParentNode,
          listSentinelNode = listSentinelNode,
          afterRef = afterRef,
          listSlotName = slotName
        )
      } else {
        if (foundInserterInPrevMap) {
          if (nextInserter.stableFirstNode == prevItemRef) {
            // Item already in the right place – no DOM move needed.
            // -- BUT! --
            // Its target slot may have changed (a different wrapper now slots the
            // same node, or the list's slot changed), so reconcile the slot in place.
            // @Note: DOM update
            nextInserter.applySlot(listParentNode, slotName)
          } else {
            // Item exists, but elsewhere. First remove any items at the cursor that
            // are not in the new list (they are leaving anyway – this often lets us
            // avoid a move), then move this item to the cursor if still needed.
            while (
              nextInserter.stableFirstNode != prevItemRef &&
              !nextInsertersMap.has(prevItemRef) &&
              !isContentEnd(prevItemRef)
            ) {
              removeOrSkipItemAtCursor()
            }
            if (nextInserter.stableFirstNode == prevItemRef) {
              // After removing the nodes above, nextInserter now sits in the right place.
              // Just as in the "right place" top-level branch above, we need to reaffirm
              // its slot, for all the same reasons (ChildNode <> SlottableChildInserter switch).
              // @Note: DOM update
              nextInserter.applySlot(listParentNode, slotName)
            } else {
              // Still not in place – this is a MOVE, so we do NOT change the count.
              // @Note: DOM update
              nextInserter.addToDynamicList(
                parent = listParentNode,
                listSentinelNode = listSentinelNode,
                afterRef = afterRef,
                listSlotName = slotName
              )
            }
          }
        } else {
          // Brand-new item – insert it at the cursor.
          currentItemCount += 1
          // @Note: DOM update
          nextInserter.addToDynamicList(
            parent = listParentNode,
            listSentinelNode = listSentinelNode,
            afterRef = afterRef,
            listSlotName = slotName
          )
        }
      }

      // Note: nextInserter is now guaranteed to be in the right place.

      afterRef = nextInserter.lastNode

      // Advance the cursor past the item we just placed.
      val afterSpan = afterRef.nextSibling
      if (isContentEnd(afterSpan)) {
        // Reached the end of our content unexpectedly early:
        // – found the trailing sentinel, or the end of the DOM
        // - this is due to external removals of nodes from the DOM
        // Correct the count; remaining items will hit the overflow
        // branch above. See the single-node algorithm's note re: issue #120.
        currentItemCount = index + 1
      } else {
        prevItemRef = afterSpan
      }
      index += 1
    }

    // Delete any leftover previous items
    while (index < currentItemCount && !isContentEnd(prevItemRef)) {
      removeOrSkipItemAtCursor()
    }

    nextInsertersMap
  }

}
