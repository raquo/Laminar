package com.raquo.laminar.inserters

import com.raquo.airstream.core.Observable
import com.raquo.ew.JsMap
import com.raquo.laminar
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.modifiers.{RenderableInserter, RenderableSeq}
import com.raquo.laminar.nodes.{ChildNode, ReactiveElement, SentinelNode}
import org.scalajs.dom

import scala.collection.immutable
import scala.scalajs.js

object ChildrenInserter {

  @deprecated("`Child` type alias is deprecated. Use ChildNode.Base", "15.0.0-M6")
  type Child = ChildNode.Base

  @deprecated("`Children`type alias is deprecated. Use immutable.Seq[ChildNode.Base]", "15.0.0-M6")
  type Children = immutable.Seq[ChildNode.Base]

  def apply[Collection[_], Component](
    childrenSource: Observable[Collection[Component]],
    renderableSeq: RenderableSeq[Collection],
    renderableInserter: RenderableInserter[Component],
    initialSlotName: js.UndefOr[String]
  ): DynamicInserter = {
    DynamicInserter(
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
    slotName: js.UndefOr[String]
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
    listTrailingSentinelRef: js.UndefOr[dom.Comment], // trailing sentinel marking the end of the list's content
    slotName: js.UndefOr[String]
  ): JsMap[dom.Node, DiffableInserter] = {

    def isContentEnd(ref: dom.Node): Boolean = {
      // `null` case only possible if external code has tampered with the
      // trailing sentinel, and we reach a point where nextSiling == null.
      ref == null || listTrailingSentinelRef.contains(ref)
    }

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

    /** Whether the trailing sentinel is after `node`, so `node` is in our span – see
      * [[InsertContext.checkTrailingSentinelIsAfter]].
      */
    def checkTrailingSentinelIsAfter(node: dom.Node): Boolean =
      listTrailingSentinelRef.exists { trailingSentinelRef =>
        InsertContext.checkTrailingSentinelIsAfter(trailingSentinelRef, node = node)
      }

    // Advance the cursor past the node at `prevItemRef`:
    //  - remove it if we track it (adjusting the count),
    //  - otherwise step over it.
    // An untracked node before our trailing sentinel is an intruder: we report it
    // (if reports are enabled) and leave it in place, like an element keeps its
    // foreign children.
    // Untracked nodes are never part of `currentItemCount`
    // (which starts at the tracked-node count).
    def removeOrSkipItemAtCursor(): Unit = {
      prevContentMap.get(prevItemRef).fold(ifEmpty = {
        // Found untracked node
        val untrackedRef = prevItemRef
        // #Note: Step over it before reporting it: the intruder callback may remove it.
        prevItemRef = untrackedRef.nextSibling
        if (checkTrailingSentinelIsAfter(untrackedRef)) {
          DomApi.untrackedNodeAlerts.send(untrackedRef)
        }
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

    /** Place nextInserter at the cursor, and return whether that worked.
      *  - The placement can be refused, e.g. an element moved into its own descendant, or
      *    an inserter moved into its own content (the error is reported, nothing changes).
      *  - If `isNewItem`, the item is added to our span, so we count it.
      */
    def placeAtCursor(nextInserter: DiffableInserter, isNewItem: Boolean): Boolean = {
      // @Note: DOM update
      val placed = nextInserter.addToDynamicList(
        parent = listParentNode,
        listSentinelNode = listSentinelNode,
        afterRef = afterRef,
        listSlotName = slotName
      )
      if (placed && isNewItem) {
        currentItemCount += 1
      }
      placed
    }

    // Map iteration preserves source order without converting the items again.
    nextInsertersMap.forEach { (nextInserter, _) =>
      val foundInserterInPrevMap: Boolean =
        prevContentMap.has(nextInserter.stableFirstNode)

      val placed = if (index >= currentItemCount) {
        // Overflow – we've consumed all previous items:
        // Just insert nextInserter at the cursor
        placeAtCursor(nextInserter, isNewItem = !foundInserterInPrevMap)
      } else {
        if (foundInserterInPrevMap) {
          if (nextInserter.stableFirstNode == prevItemRef) {
            // Item already in the right place – no DOM move needed.
            // -- BUT! --
            // Its target slot may have changed (a different wrapper now slots the
            // same node, or the list's slot changed), so reconcile the slot in place.
            // @Note: DOM update
            nextInserter.applySlot(listParentNode, slotName)
            true // placed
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
              true // placed
            } else {
              // Still not in place – this is a MOVE, so we do NOT change the count.
              placeAtCursor(nextInserter, isNewItem = false)
            }
          }
        } else {
          // Brand-new item – insert it at the cursor.
          placeAtCursor(nextInserter, isNewItem = true)
        }
      }

      if (placed) {
        // Note: nextInserter is now in the right place.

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
        }
        prevItemRef = afterSpan
        index += 1
      } else {
        // Refused: skip this item, as if it wasn't in the new list. It lives elsewhere, so
        // `afterRef` and the cursor stay in our span, and we don't track it.
        // #Note: deleting the current entry is safe during JS Map iteration.
        nextInsertersMap.delete(nextInserter.stableFirstNode)
      }
    }

    // Delete any leftover previous items
    while (index < currentItemCount && !isContentEnd(prevItemRef)) {
      removeOrSkipItemAtCursor()
    }

    // Report any intruders after our last item. Only untracked nodes can be left
    // before the content end, and they're ours if the trailing sentinel is after them.
    while (!isContentEnd(prevItemRef) && checkTrailingSentinelIsAfter(prevItemRef)) {
      removeOrSkipItemAtCursor()
    }

    nextInsertersMap
  }

}
