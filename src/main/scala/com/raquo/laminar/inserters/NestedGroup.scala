package com.raquo.laminar.inserters

import com.raquo.airstream.ownership._
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.nodes.{ChildNode, OwnerNode, ReactiveElement, SentinelNode}
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.|

final class NestedGroup(
  sentinelNode: SentinelNode,
  insertFn: (InsertContext, Owner) => Subscription,
)(
  initialParent: ReactiveElement.Base, // This group can be moved. See `nestedInsertContext.currentParentNode` for current value.
  initialOwner: OwnerNode.Base,
  initiallyPlaceAfterRefOpt: js.UndefOr[dom.Node], // initial sentinel node mounting point
  initiallyRequiresTrailingSentinel: Boolean, // true if rendering this group nested inside `children <--`
  initialSlotName: String | Unit
) {

  private[laminar] lazy val leadingSentinel: SentinelNode = sentinelNode

  // -- Init sequence --

  // A. Reserve insertion spot. From now on, the sentinel follows `initialOwner`'s lifecycle.

  insertOrAppendChild(
    parent = initialParent,
    owner = initialOwner,
    newChild = leadingSentinel,
    afterRefOpt = initiallyPlaceAfterRefOpt,
    slotName = initialSlotName
  )

  private val nestedInsertContext: InsertContext = {
    val ctx = InsertContext.unsafeMakeReservedSpotContext(
      sentinelNode = leadingSentinel,
      initialParentNode = initialParent,
      initialSlotName = initialSlotName
    )
    ctx
  }

  if (initiallyRequiresTrailingSentinel) {
    ensureTrailingSentinel()
  }

  // B. Create subscription to run this inserter's logic

  private val nestedSubscription: DynamicSubscription = {
    DynamicSubscription.unsafe(
      leadingSentinel.dynamicOwner,
      activate = owner => insertFn(nestedInsertContext, owner)
    )
  }

  // --

  /** The last DOM node of this group's span.
    *  - As a `children <--` list item, its trailing sentinel – a stable end marker even when the
    *    content is empty.
    *  - As a lightweight static mount (no list-item trailing sentinel), the actual end of the
    *    current content (the trailing sentinel for `children <--`, else the single content node,
    *    else the sentinelNode, which IS our [[leadingSentinel]]).
    */
  private[laminar] def lastNode: dom.Node = nestedInsertContext.lastNodeInDom

  /** Call this if / when this group is rendered as a `children <--` list item. */
  private[laminar] def ensureTrailingSentinel(): Unit = {
    nestedInsertContext.forceTrailingSentinel()
  }

  /** Place this already-rendered group right after `afterRefOpt` in `newParent` (or append
    * it, if `afterRefOpt` is absent) WITHOUT re-mounting, mirroring how a plain element can
    * be moved – within its parent, or to a different parent.
    *
    * This is the single entry point for every re-placement of an existing group.
    *
    * Whatever the group's previous placement, it ends up in the shape and lifecycle order
    * that it would have had if it was created at its new place.
    *
    * @param newSlotName already resolved against the group's own slot (innermost wins)
    * @param insertAsListItem  true if the new place is a `children <--` list
    */
  private[laminar] def moveTo(
    newParent: ReactiveElement.Base,
    newOwner: OwnerNode.Base,
    afterRefOpt: dom.Node | Unit,
    newSlotName: String | Unit,
    insertAsListItem: Boolean
  ): Unit = {
    if (insertAsListItem) {
      ensureTrailingSentinel()
    }
    val nextParentAndOwner = Some((newParent, newOwner))
    // Unmounting: stop the inner inserter and unmount the content while it's still in place.
    leadingSentinel.willSetParent(nextParentAndOwner)
    if (newParent eq nestedInsertContext.currentParentNode) {
      moveWithinParent(afterRefOpt, newSlotName)
    } else {
      moveToParent(newParent, afterRefOpt, newSlotName)
    }
    // Mounting: the inner inserter updates its content in its new place, then it mounts.
    leadingSentinel.setParent(nextParentAndOwner)
  }

  /** Reposition this group's span within its current parent. The parent of the group's nodes
    * and the owner of its content don't change, so this is a raw DOM move. (The owner of the
    * group itself is updated by [[moveTo]].)
    */
  private def moveWithinParent(
    afterRefOpt: dom.Node | Unit,
    newSlotName: String | Unit
  ): Unit = {
    val parentRef = nestedInsertContext.currentParentNode.ref
    // Our leading sentinel is in this parent, so `lastChild` is never null.
    var reference = afterRefOpt.getOrElse(parentRef.lastChild)
    val lastRef = lastNode
    var node: dom.Node = leadingSentinel.ref
    var continue = true
    while (continue) {
      val nextNode = node.nextSibling // capture before `insertAfter` moves `node` away
      continue = node ne lastRef
      DomApi.raw.insertAfter(
        parent = parentRef,
        newChild = node,
        referenceChild = reference
      )
      reference = node
      node = nextNode
    }
    // Re-affirm slot, following last-write-wins principle, same as `moveToParent`.
    applySlot(newSlotName)
  }

  /** Move this whole group to a new parent. Its content stays owned by our sentinel, so this
    * only updates the DOM, the content's parent, and slots. (The owner of the group itself is
    * updated by [[moveTo]].)
    */
  private def moveToParent(
    newParent: ReactiveElement.Base,
    afterRefOpt: dom.Node | Unit,
    newSlotName: String | Unit
  ): Unit = {

    // Compile a list of inserters matching the actual nodes in the DOM.
    // We want to move actual de-facto DOM content, without re-stealing anything.
    val contentInserters = nestedInsertContext.currentContentInsertersFromDom

    // Move the leading sentinel raw: its parent and owner are set by `moveTo`.
    val maybeDomError = afterRefOpt.fold(
      ifEmpty = {
        DomApi.raw.appendChild(
          parent = newParent.ref,
          child = leadingSentinel.ref
        )
      }
    ) { afterRef =>
      DomApi.raw.insertAfter(
        parent = newParent.ref,
        newChild = leadingSentinel.ref,
        referenceChild = afterRef
      )
    }
    maybeDomError.foreach(DomApi.maybeReportDomError)

    nestedInsertContext.trailingSentinelNodeOpt.foreach { trailingSentinel =>
      DomApi.insertChildAfter(
        parent = newParent,
        owner = leadingSentinel,
        newChild = trailingSentinel,
        referenceChildRef = leadingSentinel.ref,
        slotName = newSlotName
      )
    }

    // Move content nodes (without unnecessary re-mounting)
    var lastRef: dom.Node = leadingSentinel.ref
    contentInserters.forEach { inserter =>
      // Note: this calls `moveTo` internally if this nested inserter is dynamic.
      inserter.addToDynamicList(
        parent = newParent,
        listSentinelNode = leadingSentinel,
        afterRef = lastRef,
        listSlotName = newSlotName
      )
      lastRef = inserter.lastNode
    }

    // Commit the group's new parent and slot on the context. This is what redirects the
    // inner inserter's future emissions (which read `currentParentNode` and `currentSlotName`)
    // to the new destination.
    nestedInsertContext.setCurrentParentNode(newParent)
    nestedInsertContext.setCurrentSlotName(newSlotName)
  }

  private[laminar] def applySlot(newSlotName: String | Unit): Unit = {
    val parent = nestedInsertContext.currentParentNode
    // Only the actual de-facto DOM content: nodes stolen out of our span are not ours to slot.
    nestedInsertContext.currentContentInsertersFromDom.forEach { inserter =>
      inserter.applySlot(parent, newSlotName)
    }
    nestedInsertContext.setCurrentSlotName(newSlotName)
  }

  /** @param keepItem         Content items to leave in the parent's DOM – see
    *                         [[InsertContext.removeContentMapNodesFromDom]]
    * @param newKeptItemOwner The owner to transfer keepItem-s to, so that their
    *                         subscriptions survive the removal from this group.
    */
  private[laminar] def removeFromParent(
    keepItem: dom.Node => Boolean,
    newKeptItemOwner: OwnerNode.Base
  ): Unit = {
    // Stop the inner inserter first, so it can't react to its content's teardown.
    nestedSubscription.kill()

    // Then remove the inner inserter's content from the DOM (whatever shape it took –
    // a `children <--` list, a `children.command` span, or a plain `child <--` / `text <--`
    // node), tearing down any per-item lifecycle. The context knows its own content type,
    // so this one call picks the right teardown strategy.
    // Kept items are left in the parent, exactly where this group's span was.
    nestedInsertContext.clearPreviousInserterContent(
      replaceContentMapWithSingleNode = js.undefined,
      nextInserterType = js.undefined,
      keepItem = keepItem,
      newKeptItemOwner = newKeptItemOwner
    )

    // Remove the sentinel nodes from the parent DOM. Use the CURRENT parent (the group may
    // have been moved to a different list since it was created). Removing the leading
    // sentinel unmounts it, but there is nothing left in its owner by now.
    val currentParent = nestedInsertContext.currentParentNode
    DomApi.removeChild(parent = currentParent, child = nestedInsertContext.sentinelNode)
    nestedInsertContext.trailingSentinelNodeOpt.foreach { trailingSentinel =>
      DomApi.removeChild(parent = currentParent, child = trailingSentinel)
    }
  }

  private def insertOrAppendChild(
    parent: ReactiveElement.Base,
    owner: OwnerNode.Base,
    newChild: ChildNode.Base,
    afterRefOpt: dom.Node | Unit,
    slotName: String | Unit
  ): Unit = {
    afterRefOpt.fold(
      ifEmpty = {
        DomApi.appendChild(
          parent = parent,
          owner = owner,
          child = newChild,
          slotName = slotName
        )
      }
    ) { afterRef =>
      DomApi.insertChildAfter(
        parent = parent,
        owner = owner,
        newChild = newChild,
        referenceChildRef = afterRef,
        slotName = slotName
      )
    }
  }
}
