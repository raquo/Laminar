package com.raquo.laminar.inserters

import com.raquo.ew.{JsArray, JsMap}
import com.raquo.laminar.domapi.{DomApi, DomError}
import com.raquo.laminar.nodes._
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.|

// #TODO[Naming] This feels more like InserterState?
//  "Extra nodes" are more like "content nodes"

// @Note only parentNode and sentinelNode are used by all Inserter-s.
//  - Other fields may remain un-updated if they are not needed for a particular use case.

/**
  * InsertContext represents the state of the DOM inside an inserter block like `child <-- ...`,
  * `children <-- ...`, `text <-- ...`, etc. The data stored in this context is used
  * by Laminar to efficiently update the DOM, to detect (and recover from) external changes
  * to the DOM, and for other related tasks.
  *
  * InsertContext is a mutable data structure that is created once for each inserter, and the
  * inserter updates it as it processes new data. `onMountInsert` has one context of its own,
  * reused for whatever it renders on every mount. A new inserter rendered there takes over the
  * previous content. This allows for intuitive preservation of DOM state if the element is
  * unmounted and mounted again (for example, `onMountInsert(child <-- stream)` will
  * keep the last emitted child in the DOM even if the element is unmounted and re-mounted).
  *
  * #Note: The params that describe `extraNodes` below can get out of sync with the real DOM.
  *
  * This can happen if an child element is removed from the DOM – either externally, or more
  * likely because it was moved from this inserter into another one, and the addition to the
  * other inserter was processed before the removal from this inserter is processed (the
  * order of these operations depends on the propagation order of the observables feeding
  * these two inserters). The Inserter code must account for this and not fail in such cases,
  * and must correct the values accordingly on the next observable update.
  *
  * #Note: The params that describe `extraNodes` below must be kept consistent manually (#Perf)
  *
  *                              Inserter "steals" an element from this one just before the
  *                              observable source of this inserter provides a new list of
  *                              children (with the stolen element removed from the list).
  *
  * @param sentinelNode        - A special invisible comment node that tells Laminar where to
  *                              insert the dynamic children, and where to expect previously
  *                              inserted dynamic children. Content nodes always live AFTER
  *                              this sentinel, which stays put for the life of the context –
  *                              this is what lets users move an element from one inserter to
  *                              another, or externally remove elements an inserter added.
  */
final class InsertContext(
  val sentinelNode: SentinelNode,
  initialParentNode: ReactiveElement.Base,
  initialSlotName: js.UndefOr[String]
) {

  private var _currentParentNode: ReactiveElement.Base = initialParentNode

  /** The element that CURRENTLY hosts this inserter's content.
    *
    * It can change in one scenario: if this [[InsertContext]] was created by
    * a [[NestedGroup]] inside a `children <--` inserter, AND this exact
    * nested group was later moved into ANOTHER `children <--` inserter.
    *
    * In that scenario, we want to keep the nodes in the nested group mounted,
    * and I haven't figured out how to implement that without making parentNode
    * mutable on InserterContext. Maybe in the future I can isolate this
    * mutability to NestedGroup itself, but the shape of `insertFn` is
    * preventing that right now.
    */
  def currentParentNode: ReactiveElement.Base = _currentParentNode

  /** Point this context at a new host element.
    * #Warning: Only a [[NestedGroup]] move should call this – see [[currentParentNode]].
    */
  def setCurrentParentNode(newParentNode: ReactiveElement.Base): Unit = {
    _currentParentNode = newParentNode
  }

  // --

  /** The slot CURRENTLY in effect for content inserted into this context.
    *
    * Like [[currentParentNode]], this is mutable because a [[NestedGroup]]
    * can be moved between `children <--` lists: on such a move the group
    * resolves the destination list's slot against its own and stores the
    * result here, so that the inner inserter's future emissions (which read
    * this value) pick up the destination's slot.
    */
  private var _currentSlotName: js.UndefOr[String] = initialSlotName

  def currentSlotName: js.UndefOr[String] = _currentSlotName

  def setCurrentSlotName(newSlotName: js.UndefOr[String]): Unit = {
    _currentSlotName = newSlotName
  }

  // --

  /** A comment node marking the END of this context's span. Present when EITHER is true:
    *  - [[InserterType.needsTrailingSentinel]] (true for multi-node inserters), OR
    *  - [[_forceTrailingSentinel]] (true for list items under `children <--`)
    */
  private var _trailingSentinelNodeOpt: js.UndefOr[CommentNode] = js.undefined

  def trailingSentinelNodeOpt: js.UndefOr[CommentNode] = _trailingSentinelNodeOpt

  // --

  private var _forceTrailingSentinel: Boolean = false

  // --

  private var _lastInserterType: js.UndefOr[InserterType] = js.undefined

  def lastInserterType: js.UndefOr[InserterType] = _lastInserterType

  // --

  /** Inserters that are rendered into this context.
    * Does not include sentinel node(s).
    *
    * (inserter.stableFirstNode -> inserter)
    */
  var contentMap: JsMap[dom.Node, DiffableInserter] = new JsMap()

  /** The owner our content follows instead of [[sentinelNode]] while it's parked
    * (see [[transferContentToOwner]]).
    */
  private var _parkingOwnerOpt: js.UndefOr[OwnerNode.Base] = js.undefined

  /** Whether `item` is still our content: it follows our lifecycle. */
  private[laminar] def isOwnContent(item: DiffableInserter): Boolean = {
    item.isOwnedBy(sentinelNode) || _parkingOwnerOpt.exists(item.isOwnedBy)
  }

  /** Our contentMap item whose span starts at `node`, if any.
    *
    * An item keeps its [[contentMap]] entry after someone else takes it, and the DOM can't
    * always tell: e.g. our content `e`, after `parent.amend(e)` when our span ends the
    * parent, stays right where it was, but it follows its new owner now, so it's not ours.
    *
    * @param checkOwnership If true, we return the item only if we still own it.
    */
  private[laminar] def contentMapItem(
    node: dom.Node,
    checkOwnership: Boolean
  ): js.UndefOr[DiffableInserter] = {
    val maybeItem = contentMap.get(node)
    if (!checkOwnership || maybeItem.exists(isOwnContent)) {
      maybeItem
    } else {
      js.undefined
    }
  }

  /** Take over `sourceCtx`'s content, leaving it in place in the DOM, and leaving `sourceCtx`
    * empty. The content now follows our sentinel's lifecycle. It's not re-mounted, unless
    * our sentinel has a different lifecycle state than `sourceCtx`'s sentinel.
    *
    * #Warning: Only for [[NestedGroup]] init – see [[NestedGroup.TakeOverContent]] and
    *  [[NestedGroup.TakeOverGroup]]. This target context must be fresh, and its sentinel
    *  not placed yet: the group places it right after `sourceCtx`'s sentinel, i.e. right
    *  before the adopted content.
    */
  private[laminar] def adoptContentOf(sourceCtx: InsertContext): Unit = {
    if (sentinelNode.maybeParent.nonEmpty || contentMap.size != 0 || _lastInserterType.nonEmpty) {
      throw new Exception("adoptContentOf: this context is already in use. This is a bug in Laminar.")
    }
    // Copy the DOM state of sourceCtx into this context
    sourceCtx.currentContentInsertersFromDom.forEach { inserter =>
      inserter.transferToOwner(sentinelNode)
      inserter.addToInsertersMap(contentMap)
    }
    _trailingSentinelNodeOpt = sourceCtx._trailingSentinelNodeOpt
    setNextInserterType(sourceCtx._lastInserterType) // drops the trailing sentinel if not needed

    // Clear the state of sourceCtx
    sourceCtx.contentMap.clear()
    sourceCtx._trailingSentinelNodeOpt = js.undefined
    sourceCtx._lastInserterType = js.undefined
  }

  /** Make all our content follow `owner`'s lifecycle, without moving it in the DOM.
    * Used to park `onMountInsert` content while its element is not ready.
    */
  private[laminar] def transferContentToOwner(owner: OwnerNode.Base): Unit = {
    currentContentInsertersFromDom.forEach(_.transferToOwner(owner))
    _parkingOwnerOpt = if (owner eq sentinelNode) js.undefined else owner
  }

  /** Get the inserter in contentMap, or throw if there are multiple inserters there.
    * Precondition: the inserter currently using this context is a single-node inserter.
    */
  def singleContentMapItem: js.UndefOr[DiffableInserter] = {
    val numInserters = contentMap.size
    if (numInserters == 0) {
      js.undefined
    } else if (numInserters == 1) {
      contentMap.entries().next().value._2
    } else {
      throw new Exception(s"singleContentMapItem: Found multiple (${numInserters}) content nodes without trailing sentinel. This is a bug in Laminar.")
    }
  }

  // --

  /** Why this works: any multi-node inserter will have a trailing sentinel node at all times,
    * and singleContentMapItem.lastNode + sentinelNode cover all other possibilities.
    *
    * In case of `singleContentMapItem`, we only use that node if it's actually found in the DOM
    * after the leading sentinel where it belongs, AND is still ours (see [[contentMapItem]]).
    * Otherwise, it's been stolen, so we report the leading sentinel as the de-facto last node
    * instead.
    */
  def lastNodeInDom: dom.Node = {
    _trailingSentinelNodeOpt.map(_.ref)
      .orElse {
        singleContentMapItem
          .filter { item =>
            item.stableFirstNode == sentinelNode.ref.nextSibling && isOwnContent(item)
          }
          .map(_.lastNode)
      }
      .getOrElse(sentinelNode.ref)
  }

  /** Call this if / when this group is rendered as a `children <--` list item. */
  def forceTrailingSentinel(): Unit = {
    _forceTrailingSentinel = true
    ensureTrailingSentinel()
  }

  private def ensureTrailingSentinel(): Unit = {
    if (_trailingSentinelNodeOpt.isEmpty) {
      val trailingSentinel = new CommentNode("")
      DomApi.insertChildAfter(
        parent = currentParentNode,
        owner = sentinelNode,
        newChild = trailingSentinel,
        referenceChildRef = lastNodeInDom,
        slotName = js.undefined // comment nodes are never slotted
      )
      _trailingSentinelNodeOpt = trailingSentinel
    }
  }

  /** Remove all our content for good, both from contentMap and from the DOM,
    * and switch inserter type to `nextInserterType`.
    */
  private[inserters] def removeAllContent(nextInserterType: InserterType): Unit = {
    removeContentMapNodesFromDom(
      keepItem = InsertContext.keepNoItems,
      newKeptItemOwner = sentinelNode // N/A because no items are kept
    )
    contentMap.clear()
    setNextInserterType(nextInserterType)
  }

  /** Remove all our content for good, both from contentMap and from the DOM,
    * except the `keepItem`, which is left in place for the caller to re-place.
    */
  private[inserters] def removeAllContent(
    keepItem: DiffableInserter,
    nextInserterType: InserterType
  ): Unit = {
    removeContentMapNodesFromDom(
      keepItem = node => node eq keepItem.stableFirstNode,
      newKeptItemOwner = sentinelNode
    )
    contentMap.clear()
    keepItem.addToInsertersMap(contentMap)
    setNextInserterType(nextInserterType)
  }

  /** Remove all our content for good, both from contentMap and from the DOM,
    * except the `keepItem`-s, which are left in place for the caller to re-place.
    *
    * @param keepItem         Items to leave in the DOM – see [[removeContentMapNodesFromDom]].
    * @param newKeptItemOwner New owner of the kept items – see [[removeContentMapNodesFromDom]].
    */
  private[inserters] def removeAllContent(
    keepItem: dom.Node => Boolean,
    newKeptItemOwner: OwnerNode.Base
  ): Unit = {
    removeContentMapNodesFromDom(keepItem = keepItem, newKeptItemOwner = newKeptItemOwner)
    contentMap.clear()
    setNextInserterType(js.undefined)
  }

  def setNextInserterType(nextInserterType: js.UndefOr[InserterType]): Unit = {
    if (nextInserterType.exists(_.needsTrailingSentinel) || _forceTrailingSentinel) {
      ensureTrailingSentinel()
    } else {
      _trailingSentinelNodeOpt.foreach { trailingSentinel =>
        DomApi.removeChild(parent = currentParentNode, child = trailingSentinel)
        _trailingSentinelNodeOpt = js.undefined
      }
    }
    // Update context inserter type
    _lastInserterType = nextInserterType
  }

  /** Walk this context's span forward from [[sentinelNode]], removing every tracked
    * ([[contentMap]]) item from the DOM except those matching `keepItem`.
    *
    * The walk only touches tracked nodes that are still ours: a node that has been moved
    * elsewhere belongs to its new host, and we ignore it, even if its new host placed it again
    * right where it was (see [[contentMapItem]]). Where the walk stops depends on
    * whether we have a [[_trailingSentinelNodeOpt]]:
    *  - A trailing sentinel (in `children <--` / `children.command <--`) marks the
    *    definite end of our content, so:
    *    - We walk right up to it. A node moved elsewhere is outside our span, so we never
    *      reach it.
    *    - We REPORT and REMOVE any node in between the leading and trailing sentinels that we
    *      don't recognize (an intruder), unless `keepItem` matches it – see notes/intruders.md.
    *    - If the trailing sentinel turns out to be misplaced, we leave untracked nodes
    *      alone, and keep removing the tracked items that we still own, up to the
    *      trailing sentinel or the end of the parent – see
    *      [[InsertContext.checkTrailingSentinelIsAfter]].
    *  - Without a trailing sentinel (in `child <--` / `text <--`), our span has no end marker, so:
    *    - We stop quietly at the first node that's not ours: it's simply the next sibling
    *      after our content (we can't tell an intruder from a legitimate following sibling).
    *    - We stop even at a kept item: e.g. the item replacing our content may already sit
    *      right after our sentinel, and we must not walk into its span, even if it contains
    *      nodes that we still track, but that it has taken from us.
    *
    * #Note: this does NOT update [[contentMap]] to match the new DOM.
    *
    * @param keepItem         Called with each item's `stableFirstNode`, the item's identity (the
    *                         same key as in [[contentMap]]): the node itself for a plain or
    *                         slotted node, or the leading sentinel for a dynamic inserter.
    *
    *                         `keepItem` is also applied recursively inside the removed dynamic
    *                         items: a kept item is left in place under the same parent (a dynamic
    *                         inserter with its whole span and live subscription), even if the
    *                         nested group that contained it is torn down. It's transferred to
    *                         `newKeptItemOwner` before that happens, so it's not unmounted. This
    *                         lets the caller re-insert it seamlessly.
    *
    * @param newKeptItemOwner Typically the caller's own [[sentinelNode]], since that's where
    *                         the caller is going to place the kept items.
    *
    *                         #Warning: The caller must promptly place every kept item into the
    *                          DOM where it belongs, and track it there. A kept item is left where
    *                          it was, untracked by this context – and if it came from inside a
    *                          removed nested group, it's untracked by anyone. Until it's placed,
    *                          any walk over its span would see it as an intruder and remove it
    *                          without unmounting it – see notes/kept-items.md.
    */
  def removeContentMapNodesFromDom(
    keepItem: dom.Node => Boolean,
    newKeptItemOwner: OwnerNode.Base
  ): Unit = {
    var maybeRef = sentinelNode.ref.nextSibling
    // Set at the first untracked node that the trailing sentinel isn't after.
    var isSentinelMisplaced = false
    var continue = true
    while (continue && maybeRef != null) {
      val childRef = maybeRef
      val maybeItem = contentMapItem(
        childRef,
        checkOwnership = _trailingSentinelNodeOpt.isEmpty || isSentinelMisplaced
      )
      if (_trailingSentinelNodeOpt.exists(_.ref == childRef)) {
        // Reached the end of our span. Stop.
        continue = false
      } else if (keepItem(childRef)) {
        // An item we're keeping. Leave it in place.
        maybeItem
          .fold {
            // The childRef we found in the DOM is an untracked node...
            if (_trailingSentinelNodeOpt.nonEmpty) {
              // with trailing sentinel, we can just step over it (no need to report it,
              // since we were asked to keep it)
              maybeRef = childRef.nextSibling
            } else {
              // without trailing sentinel, we have to assume that we reached the end of the span.
              continue = false
            }
          } { inserter =>
            // A tracked item: step over it (in one go, if it's a nested inserter's span),
            // and keep clearing whatever old content sits after it.
            // - Our sentinel owns this item, and if we're a nested group being torn down,
            //   removing our sentinel would unmount it. So we live-transfer it to its new
            //   owner first.
            inserter.transferToOwner(newKeptItemOwner)
            maybeRef = inserter.lastNode.nextSibling
          }
      } else {
        maybeItem.fold {
          if (_trailingSentinelNodeOpt.isEmpty) {
            // No trailing sentinel: the first untracked node is
            // the next sibling after our span. Stop.
            continue = false
          } else if (isSentinelMisplaced || !checkTrailingSentinelIsAfter(childRef)) {
            // We can't tell where our span ends, so we leave this node alone,
            // and keep looking for our own items.
            isSentinelMisplaced = true
            maybeRef = childRef.nextSibling
          } else {
            // Our content definitively extends to the trailing sentinel, so this
            // untracked node sitting before it is an intruder. We remove it along with
            // our content, like removing an element removes its foreign children –
            // see notes/intruders.md.
            val parentRef = childRef.parentNode
            // Step over the intruder before the callback, which may remove it.
            maybeRef = childRef.nextSibling
            DomApi.untrackedNodeAlerts.send(childRef)
            if (childRef.parentNode eq parentRef) {
              // The callback didn't remove the intruder, so we remove it.
              // @Note: DOM update
              DomApi.raw.removeChild(
                parent = parentRef,
                child = childRef
              ).foreach { err =>
                DomApi.maybeReportDomError(err, s"Can not remove ${DomApi.quoteNode(childRef)} from ${DomApi.quoteNode(parentRef)}")
              }
            }
          }
        } { inserter =>
          // Capture the continuation BEFORE removal mutates the DOM, and jump by `lastNode`
          // so a multi-node span (e.g. a nested group) is stepped over in one go.
          val nextRef = inserter.lastNode.nextSibling
          // @Note: DOM update
          inserter.removeFromDynamicList(currentParentNode, keepItem, newKeptItemOwner)
          maybeRef = nextRef
        }
      }
    }
  }

  /** Walk this context's span forward from [[sentinelNode]] and collect the tracked
    * ([[contentMap]]) inserters currently present in the DOM, in DOM order.
    *
    * This is the read-only twin of [[removeContentMapNodesFromDom]] (same traversal, no DOM
    * changes). It exists because [[contentMap]] is only a lookup index: its iteration order is
    * NOT kept in sync with the DOM (e.g. `children.command <--` Prepend / Insert build the DOM
    * out of insertion order), and it retains entries for nodes that have since left our span
    * (stolen by another host). Anything that must act on our CURRENT content must therefore
    * read the DOM, not the map: exactly the nodes still between our sentinels, in the order
    * they sit there.
    *
    * Departed nodes are absent from the span, so they are skipped – they belong to their new host
    * now. Intruders (untracked nodes in our span, see notes/intruders.md) have no inserter to
    * manage them, so they are skipped too. See [[currentContentFromDom]] to include them.
    */
  def currentContentInsertersFromDom: JsArray[DiffableInserter] = {
    val result = JsArray[DiffableInserter]()
    forEachContentInDom(onItem = result.push(_), onIntruder = _ => ())
    result
  }

  /** Like [[currentContentInsertersFromDom]], but also includes intruders, in their DOM
    * positions. Used to move our whole span, intruders included – see [[NestedGroup.moveToParent]].
    *
    * Intruders can only be detected with a trailing sentinel.
    * Without it, our span ends at the first node that's not ours.
    */
  def currentContentFromDom: JsArray[DiffableInserter | dom.Node] = {
    val result = JsArray[DiffableInserter | dom.Node]()
    forEachContentInDom(onItem = result.push(_), onIntruder = result.push(_))
    result
  }

  /** Calls `onItem` for each tracked item, and `onIntruder` for each intruder in our span,
    * in DOM order. The callbacks must not change the DOM structure.
    */
  private[inserters] def forEachContentInDom(
    onItem: DiffableInserter => Unit,
    onIntruder: dom.Node => Unit
  ): Unit = {
    var nextNode = sentinelNode.ref.nextSibling
    // Set at the first untracked node that the trailing sentinel isn't after.
    var isSentinelMisplaced = false
    while (nextNode != null) {
      val node = nextNode
      if (_trailingSentinelNodeOpt.exists(_.ref == node)) {
        // Found trailing sentinel – reached the end of our span. Stop.
        nextNode = null
      } else {
        contentMapItem(
          node,
          checkOwnership = _trailingSentinelNodeOpt.isEmpty || isSentinelMisplaced
        ).fold {
          // Found untracked node...
          if (_trailingSentinelNodeOpt.isEmpty) {
            // ... Without trailing sentinel, this means we're outside of our span. Stop.
            nextNode = null
          } else if (isSentinelMisplaced || !checkTrailingSentinelIsAfter(node)) {
            // ... and we can't tell where our span ends.
            // Skip it, and keep looking for our items.
            isSentinelMisplaced = true
            nextNode = node.nextSibling
          } else {
            // ... before the trailing sentinel: an intruder.
            onIntruder(node)
            nextNode = node.nextSibling
          }
        } { inserter =>
          // Step over this inserter's whole span at once (a nested group spans many nodes).
          // Note: `lastNode` does match the DOM here: a content node reports itself (which
          //       we already found in the DOM as `node` above), and a nested dynamic item
          //       always carries a sticky trailing sentinel as a `children <--` list item,
          //       so it never falls back to a (possibly stolen) tracked node that's in
          //       contentMap but not in the DOM.
          onItem(inserter)
          nextNode = inserter.lastNode.nextSibling
        }
      }
    }
  }

  /** Whether we have a trailing sentinel, and it's after `node`, so `node` is in our span.
    * Reports a misplaced sentinel – see [[InsertContext.checkTrailingSentinelIsAfter]].
    */
  private def checkTrailingSentinelIsAfter(node: dom.Node): Boolean = {
    _trailingSentinelNodeOpt.exists { trailingSentinel =>
      InsertContext.checkTrailingSentinelIsAfter(trailingSentinel.ref, node = node)
    }
  }
}

object InsertContext {

  private[laminar] val keepNoItems: dom.Node => Boolean = _ => false

  // #TODO[Cleanup] – this is not used in Laminar anymore, only in tests. Do we need it?
  /** Reserve the spot for when we actually insert real nodes later.
    *
    * Unsafe: you must make sure yourself that sentinelNode is already
    * a child of parentNode in the real DOM.
    *
    * This method is exposed to help third parties make hydration helpers.
    *
    * #Note: `parentNode` on InsertContext is mutable.
    *  See [[InsertContext.currentParentNode]].
    */
  def unsafeMakeReservedSpotContext(
    sentinelNode: SentinelNode,
    initialParentNode: ReactiveElement.Base,
    initialSlotName: js.UndefOr[String]
  ): InsertContext = {
    // Unplaced (or raw-inserted) sentinels have no owner, so the content would never mount.
    if (!sentinelNode.maybeParent.contains(initialParentNode)) {
      throw new Exception("unsafeMakeReservedSpotContext: sentinelNode must be placed into initialParentNode (using DomApi) before creating the context.")
    }
    new InsertContext(
      sentinelNode = sentinelNode,
      initialParentNode = initialParentNode,
      initialSlotName = initialSlotName
    )
  }

  /** Whether `trailingSentinelRef` is after `node`, in the same parent, i.e. whether it
    * still marks the end of the span that `node` is in. If not, reports it as a
    * [[DomError.MisplacedSentinel]].
    *
    * This only checks that the trailing sentinel seems to be in place: one that was moved
    * further down the same parent passes it – see notes/intruders.md.
    *
    * Walks over a span check this at each untracked node they meet, so spans without
    * intruders don't pay for it. If the check fails (e.g. external code moved or removed
    * the trailing sentinel), the walk stops treating untracked nodes as intruders:
    * it leaves them alone, and doesn't report them. It still handles the tracked items
    * that we own, wherever they are in the parent.
    *
    * `node` must be a child of the span's parent.
    */
  private[inserters] def checkTrailingSentinelIsAfter(
    trailingSentinelRef: dom.Node,
    node: dom.Node
  ): Boolean = {
    val parentRef = node.parentNode
    val isAfter = (trailingSentinelRef.parentNode eq parentRef) &&
      (node.compareDocumentPosition(trailingSentinelRef) & dom.Node.DOCUMENT_POSITION_FOLLOWING) != 0
    if (!isAfter) {
      DomApi.maybeReportDomError(
        DomError.MisplacedSentinel,
        s"The trailing sentinel of an inserter in ${DomApi.quoteNode(parentRef)} is not after ${DomApi.quoteNode(node)} anymore (did something outside of Laminar move or remove it?), so Laminar can't tell where the inserter's content ends. Leaving the untracked nodes from ${DomApi.quoteNode(node)} on alone."
      )
    }
    isAfter
  }
}
