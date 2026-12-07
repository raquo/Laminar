package com.raquo.laminar.inserters

import com.raquo.airstream.ownership._
import com.raquo.laminar.api.L
import com.raquo.laminar.domapi.{DomApi, DomError}
import com.raquo.laminar.nodes.{OwnerNode, ReactiveElement, SentinelNode}
import org.scalajs.dom

import scala.scalajs.js

final class NestedGroup(
  sentinelNode: SentinelNode,
  insertFn: (InsertContext, Owner) => Subscription,
)(
  initialParent: ReactiveElement.Base, // This group can be moved. See `nestedInsertContext.currentParentNode` for current value.
  initialOwner: OwnerNode.Base,
  initialPlacement: NestedGroup.InitialPlacement, // where the leading sentinel goes
  initiallyRequiresTrailingSentinel: Boolean, // true if rendering this group nested inside `children <--`
  initialSlotName: js.UndefOr[String]
) {

  private[laminar] lazy val leadingSentinel: SentinelNode = sentinelNode

  // -- Init sequence --

  // A. Create our context. Adopted content follows our sentinel's lifecycle from now on.
  //    Our sentinel is not placed yet, so nothing activates until step C.

  private[inserters] val nestedInsertContext: InsertContext = {
    val ctx = new InsertContext(
      sentinelNode = leadingSentinel,
      initialParentNode = initialParent,
      initialSlotName = initialSlotName
    )
    // #Note – adoptContentOf is a side effect.
    initialPlacement match {
      case NestedGroup.TakeOverContent(sourceCtx) =>
        ctx.adoptContentOf(sourceCtx)
      case NestedGroup.TakeOverGroup(sourceGroup) =>
        // Stop it first, so that it can't react to anything while we take over.
        sourceGroup.nestedSubscription.kill()
        ctx.adoptContentOf(sourceGroup.nestedInsertContext)
      case _ =>
        ()
    }
    ctx
  }

  // B. Create subscription to run this inserter's logic. It's prepended ahead of adopted
  //    content, so when our sentinel mounts, this inserter updates the content before it mounts.

  private val nestedSubscription: DynamicSubscription = {
    DynamicSubscription.unsafe(
      leadingSentinel.dynamicOwner,
      activate = owner => insertFn(nestedInsertContext, owner),
      prepend = true
    )
  }

  // C. Reserve insertion spot. From now on, the sentinel follows `initialOwner`'s lifecycle.

  {
    initialPlacement.afterRef.fold(
      ifEmpty = {
        DomApi.appendChild(
          parent = initialParent,
          owner = initialOwner,
          child = leadingSentinel,
          slotName = initialSlotName
        )
      }
    ) { afterRef =>
      DomApi.insertChildAfter(
        parent = initialParent,
        owner = initialOwner,
        newChild = leadingSentinel,
        referenceChildRef = afterRef,
        slotName = initialSlotName
      )
    }
  }

  // D. Remove the group we took over, if any. It's stopped and empty, and we're in its place.
  //    Adopted content goes in our slot, as if we had rendered it (last write wins).

  initialPlacement match {
    case NestedGroup.TakeOverGroup(sourceGroup) =>
      sourceGroup.removeSentinels()
      applySlot(initialSlotName)
    case NestedGroup.TakeOverContent(_) =>
      applySlot(initialSlotName)
    case _ => ()
  }

  if (initiallyRequiresTrailingSentinel) {
    ensureTrailingSentinel()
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
    * Whatever the group's previous placement, it ends up in the lifecycle order that it would
    * have had if it was created at its new place. Its shape too, except that once a group has
    * been a `children <--` list item, it keeps its trailing sentinel even when it moves out of
    * the list (a superfluous end marker – harmless).
    *
    * The move is all or nothing, like a DOM operation: we check everything that could make
    * it fail before changing anything, and after these checks, its DOM operations can't fail.
    *
    * @param newSlotName already resolved against the group's own slot (innermost wins)
    * @param insertAsListItem  true if the new place is a `children <--` list
    * @return Whether the group was moved. If not, the move was refused (the error is
    *         reported), and nothing changed.
    */
  private[laminar] def moveTo(
    newParent: ReactiveElement.Base,
    newOwner: OwnerNode.Base,
    afterRefOpt: js.UndefOr[dom.Node],
    newSlotName: js.UndefOr[String],
    insertAsListItem: Boolean
  ): Boolean = {
    if (leadingSentinel.wouldOwnItself(newOwner)) {
      // Like moving an element into its own descendant, which the DOM refuses.
      // Without this check, a move into our own span never ends, and a move into our own
      // content creates an owner cycle that never unmounts.
      // This also rules out moving content elements into their own descendants below.
      DomApi.maybeReportDomError(
        DomError.HierarchyRequestError,
        s"Can not move inserter into its own content in ${DomApi.quoteNode(newParent.ref)}: `${DomApi.debugPath(leadingSentinel.ref).mkString(" > ")}`"
      )
      false
    } else if (!afterRefOpt.forall(NestedGroup.canInsertAfterRef(newParent, _))) {
      false
    } else {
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
      true
    }
  }

  /** Reposition this group's span within its current parent. The parent of the group's nodes
    * and the owner of its content don't change, so this is a raw DOM move. (The owner of the
    * group itself is updated by [[moveTo]].)
    */
  private def moveWithinParent(
    afterRefOpt: js.UndefOr[dom.Node],
    newSlotName: js.UndefOr[String]
  ): Unit = {
    val parentRef = nestedInsertContext.currentParentNode.ref
    // Our leading sentinel is in this parent, so `lastChild` is never null.
    var reference = afterRefOpt.getOrElse(parentRef.lastChild)
    val lastRef = lastNode
    // Right after `reference` already, or asked to go right after our own last node, which is
    // where we are. Re-inserting our nodes in place would only cause needless DOM mutations
    // (e.g. web components' disconnected / connected callbacks).
    val alreadyInPlace = {
      (leadingSentinel.ref.previousSibling eq reference) || (reference eq lastRef)
    }
    if (alreadyInPlace) {
      // Do nothing – this NestedGroup is already located at its desired location.
    } else {
      var node: dom.Node = leadingSentinel.ref
      var continue = true
      while (continue) {
        val nextNode = node.nextSibling // capture before `insertAfter` moves `node` away
        continue = node ne lastRef
        // Can't fail after `moveTo`'s checks
        DomApi.raw.insertAfter(
          parent = parentRef,
          newChild = node,
          referenceChild = reference
        ).foreach { err =>
          DomApi.maybeReportDomError(err, s"Can not move inserter's node ${DomApi.quoteNode(node)} after ${DomApi.quoteNode(reference)} in ${DomApi.quoteNode(parentRef)}")
        }
        reference = node
        node = nextNode
      }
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
    afterRefOpt: js.UndefOr[dom.Node],
    newSlotName: js.UndefOr[String]
  ): Unit = {

    // Compile a list of the actual nodes in our span, before we start moving them.
    // We want to move actual de-facto DOM content, without re-stealing anything.
    // Intruders move along with our content, just like an element's foreign children
    // move with the element – see notes/intruders.md.
    val content = nestedInsertContext.currentContentFromDom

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
    maybeDomError.foreach { err =>
      val where = afterRefOpt.fold(ifEmpty = "at the end")(afterRef => s"after ${DomApi.quoteNode(afterRef)}")
      DomApi.maybeReportDomError(err, s"Can not move inserter into ${DomApi.quoteNode(newParent.ref)} $where")
    }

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
    content.forEach { item => // DiffableInserter | dom.Node
      // #TODO[Scala2] `: Any` because in Scala 2, `|` is `js.|`, which isn't a real union type.
      (item: Any) match {
        case inserter: DiffableInserter =>
          // - This calls `moveTo` internally if this nested inserter is dynamic.
          // - This can't fail after `moveTo`'s checks, but if it does (the error is reported),
          //   we keep placing the rest after the last item we placed.
          val isPlaced = inserter.addToDynamicList(
            parent = newParent,
            listSentinelNode = leadingSentinel,
            afterRef = lastRef,
            listSlotName = newSlotName
          )
          if (isPlaced) {
            lastRef = inserter.lastNode
          }
        case intruderRef: dom.Node =>
          // Foreign node, so we can't call Laminar methods like willSetParent on it.
          applySlotToIntruder(intruderRef, newSlotName)
          DomApi.raw.insertAfter(
            parent = newParent.ref,
            newChild = intruderRef,
            referenceChild = lastRef
          ).fold {
            lastRef = intruderRef
          } { err =>
            DomApi.maybeReportDomError(err, s"Can not move intruder ${DomApi.quoteNode(intruderRef)} after ${DomApi.quoteNode(lastRef)} in ${DomApi.quoteNode(newParent.ref)}")
          }
        case other =>
          throw new Exception(s"moveToParent: unexpected content item: $other. This is a bug in Laminar.")
      }
    }

    // Commit the group's new parent and slot on the context. This is what redirects the
    // inner inserter's future emissions (which read `currentParentNode` and `currentSlotName`)
    // to the new destination.
    nestedInsertContext.setCurrentParentNode(newParent)
    nestedInsertContext.setCurrentSlotName(newSlotName)
  }

  private[laminar] def applySlot(newSlotName: js.UndefOr[String]): Unit = {
    val parent = nestedInsertContext.currentParentNode
    // Only the actual de-facto DOM content: nodes stolen out of our span are not ours to slot.
    nestedInsertContext.forEachContentInDom(
      onItem = _.applySlot(parent, newSlotName),
      onIntruder = applySlotToIntruder(_, newSlotName)
    )
    nestedInsertContext.setCurrentSlotName(newSlotName)
  }

  /** Move an intruder from our current slot to `newSlotName`. Intruders move along with
    * our content when it's moved, like foreign children of an element, so they follow our
    * slot too. See notes/intruders.md.
    *
    *  - Only if our slot actually changes. Unlike our own content, we don't re-apply an
    *    unchanged slot, since that would fight whoever inserted the intruder.
    *  - Only if the intruder is in our current slot. If something gave it a different slot,
    *    we leave it there, it takes priority.
    *  - non-Element nodes can't be slotted, so we leave them alone.
    *
    * Call this before updating `nestedInsertContext.currentSlotName`, which is our current slot.
    */
  private def applySlotToIntruder(intruder: dom.Node, newSlotName: js.UndefOr[String]): Unit = {
    val prevSlotName = nestedInsertContext.currentSlotName
    if (prevSlotName != newSlotName) {
      intruder match {
        case el: dom.Element =>
          // #TODO[Org] Intruders aren't Laminar elements, so we have to use the raw DOM API.
          val intruderSlotName = DomApi.raw.getAttribute(
            el,
            localName = L.slot.localName,
            namespaceUri = null
          )
          if (intruderSlotName == prevSlotName) {
            DomApi.raw.setAttribute(
              el,
              localName = L.slot.localName,
              qualifiedName = L.slot.name,
              namespaceUri = null,
              domValue = newSlotName.orNull[String] // null removes the attribute
            )
          }
        case _ =>
          ()
      }
    }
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
    nestedInsertContext.removeAllContent(keepItem = keepItem, newKeptItemOwner = newKeptItemOwner)

    removeSentinels()
  }

  /** Remove our sentinel nodes from the DOM, once we're stopped and have no content left.
    * Removing the leading sentinel unmounts it, but there is nothing left in its owner.
    */
  private def removeSentinels(): Unit = {
    // The CURRENT parent: the group may have been moved since it was created.
    val currentParent = nestedInsertContext.currentParentNode
    DomApi.removeChild(parent = currentParent, child = leadingSentinel)
    nestedInsertContext.trailingSentinelNodeOpt.foreach { trailingSentinel =>
      DomApi.removeChild(parent = currentParent, child = trailingSentinel)
    }
  }
}

object NestedGroup {

  /** Whether we can insert right after `afterRef` in `parent`. If not, reports an error like
    * the DOM's own, which a group checks before changing anything – see [[NestedGroup.moveTo]].
    */
  private[inserters] def canInsertAfterRef(parent: ReactiveElement.Base, afterRef: dom.Node): Boolean = {
    if (afterRef.parentNode eq parent.ref) {
      true
    } else {
      DomApi.maybeReportDomError(
        DomError.NotFoundError,
        s"Can not place inserter after ${DomApi.quoteNode(afterRef)}: it's not a child of ${DomApi.quoteNode(parent.ref)}"
      )
      false
    }
  }

  /** Where a new group's leading sentinel goes. */
  sealed trait InitialPlacement {

    /** The node to put the leading sentinel right after, or None to append it to the parent. */
    val afterRef: Option[dom.Node]
  }

  /** At the end of the parent. */
  case object Append extends InitialPlacement {
    override val afterRef: Option[dom.Node] = None
  }

  /** Right after `ref`. */
  final case class After(ref: dom.Node) extends InitialPlacement {
    override val afterRef: Option[dom.Node] = Some(ref)
  }

  /** In place of `ctx`'s content: the group takes it over, leaving it where it is in the DOM,
    * without re-mounting it. See [[InsertContext.adoptContentOf]].
    */
  final case class TakeOverContent(ctx: InsertContext) extends InitialPlacement {
    // Right before the adopted content – see `currentContentInsertersFromDom`.
    override val afterRef: Option[dom.Node] = Some(ctx.sentinelNode.ref)
  }

  /** In place of `group`: like [[TakeOverContent]] with `group`'s content, but also stops
    * `group`'s inserter first, and removes `group` (now empty) from the DOM afterwards.
    *
    * #Warning: the caller must forget `group` – it's dead now.
    */
  final case class TakeOverGroup(group: NestedGroup) extends InitialPlacement {
    // Right before the adopted content – see `currentContentInsertersFromDom`.
    override val afterRef: Option[dom.Node] = Some(group.leadingSentinel.ref)
  }
}
