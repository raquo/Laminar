package com.raquo.laminar.inserters

import com.raquo.airstream.ownership.{Owner, Subscription}
import com.raquo.ew
import com.raquo.laminar.modifiers.Modifier
import com.raquo.laminar.nodes.{ChildNode, OwnerNode, ParentNode, ReactiveElement, SentinelNode}
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.|

/** Inserter is a class that can insert child nodes into [[InsertContext]].
  *
  * This is needed in `onMountInsert`, or when rendering dynamic children
  * with `child <-- ...`, `children <-- ...`, etc.
  *
  * If you don't have a [[InsertContext]], you can render the Inserter
  * just by calling its `apply` method. It will work the same way as
  * rendering any other child node, static or dynamic, would.
  *
  * So, you can use [[Inserter]] essentially as a supertype of regular Laminar
  * nodes and dynamic inserters like `children <-- ...`. We use it this way in
  * `onMountInsert`, for example.
  */
sealed trait Inserter extends Modifier[ReactiveElement.Base] {

  private[laminar] def addToInsertersMap(contentMap: ew.JsMap[dom.Node, DiffableInserter]): Unit

  /** Used by `onMountInsert`, on every mount: render into its spot's context, `ctx`,
    * replacing or taking over the spot's previous content.
    */
  private[laminar] def renderOnMount(ctx: InsertContext): Unit
}

/** Diffable inserters are used in `children <--` diffing and tracking logic.
  *
  * [[SlottableChildrenInserter]] is the only inserter thst ISN'T diffable,
  * and that is because we can't implement a `stableFirstNode` for it –
  * it has no sentinel, and its first content node is not unique,
  * a ChildNode inserter would have the same identity, confusing the
  * diffing algorithm which looks up inserters by their `stableFirstNode`
  * identity.
  *
  * To work around this limitation, [[SlottableChildrenInserter]] inserts
  * its contents one-by-one into `contentMap`, to be managed by the diffing
  * algorithm.
  */
trait DiffableInserter extends Inserter {

  /** This is the inserter equivalent of calling `setParent(Some(parent))` on each of
    * its nodes: This inserter's nodes are added to parent, their subscriptions
    * are set up, etc.
    *
    * Like `setParent`, if this inserter is already placed (in this list, or elsewhere),
    * this moves it to the new position without re-mounting. Either way, this re-affirms
    * the list's slot on its content.
    *
    * Should be paired with [[removeFromDynamicList]].
    *
    * @param listSentinelNode the node whose lifecycle this item will follow – the list's sentinel.
    * @param afterRef         the raw DOM node under `parent` after which this inserter's nodes
    *                         should be inserted.
    * @return Whether the item was placed. If not, the placement was refused (the DOM error is
    *         reported, e.g. an element moved into its own descendant), and nothing changed.
    */
  private[laminar] def addToDynamicList(
    parent: ReactiveElement.Base,
    listSentinelNode: SentinelNode,
    afterRef: dom.Node,
    listSlotName: String | Unit
  ): Boolean

  /** This is the inserter equivalent of calling `setParent(None)` for each of its nodes:
    * This inserter's nodes are removed from the parent, their subscriptions cleaned up,
    * etc.
    *
    * Pre-requisite: you must have called [[addToDynamicList]]
    *                with the same parent before calling this.
    *
    * @param keepNestedItem   Items nested INSIDE this inserter that must be left in place
    *                         rather than removed – see [[InsertContext.removeContentMapNodesFromDom]].
    *                         #Warning: The caller is responsible for checking whether THIS
    *                          inserter's own `stableFirstNode` against `keepItem`.
    * @param newKeptItemOwner The owner to transfer the kept nested items to.
    */
  private[laminar] def removeFromDynamicList(
    parent: ReactiveElement.Base,
    keepNestedItem: dom.Node => Boolean,
    newKeptItemOwner: OwnerNode.Base
  ): Unit

  /** Make this item follow `owner`'s lifecycle, without moving it in the DOM.
    * Pre-requisite: this item is placed somewhere.
    */
  private[laminar] def transferToOwner(owner: OwnerNode.Base): Unit

  /** Whether this item currently follows `owner`'s lifecycle. False if it's not placed. */
  private[laminar] def isOwnedBy(owner: OwnerNode.Base): Boolean

  /** Applies to the element(s) currently in this inserter.
    *
    * DynamicInserter also records the name on its context, so elements it inserts
    * LATER (as its observable emits) are slotted the same way – its slot must
    * persist, not just apply to the current content.
    */
  private[laminar] def applySlot(
    debugParent: ParentNode.Base,
    slotName: String | Unit
  ): Unit

  /** The first DOM node of this item's span (valid after [[addToDynamicList]]).
    *  - Must always return the same node for the same inserter
    *    - Implementations must override this with a `val` or `lazy val`.
    *  - For single static nodes (e.g. [[ChildNode]]), this is the node itself.
    *  - For dynamic inserters, it's the leading sentinel.
    *
    * [[SlottableChildInserter.stableFirstNode]] is an abstraction leak that,
    * strictly speaking, does not fit the requirements, but we work around it.
    *
    * [[SlottableChildrenInserter]] does not have this at all – see its scaladoc.
    */
  private[laminar] def stableFirstNode: dom.Node

  /** The last DOM node of this item's span.
    *
    * For some inserters, it's the trailing sentinel node.
    * It can be `eq` to [[stableFirstNode]], e.g. for single static node inserters.
    */
  private[laminar] def lastNode: dom.Node

  override private[laminar] def addToInsertersMap(
    contentMap: ew.JsMap[dom.Node, DiffableInserter]
  ): Unit = {
    contentMap.set(stableFirstNode, this)
  }
}

trait Slottable[+Self <: Inserter] { this: Inserter =>

  /** Create a view of the inserter that slots its content into `slotName`.
    * Used by [[com.raquo.laminar.nodes.Slot]] to slot content into web components.
    *
    * The view keeps the inserter's identity: it inserts the same content, and placing
    * either one places that content, like placing the same element.
    */
  def withSlotName(slotName: String): Self with Slottable[Self]
}

trait StaticInserter extends Inserter

// @TODO[API] Inserter really wants to extend Binder. And yet.

/** Inserter is a modifier that lets you insert child node(s) on mount.
  * When used with onMountInsert, it "immediately" reserves an insertion
  * spot and then on every mount it inserts the node(s) into the same spot.
  *
  * Note: As a Modifier this is not idempotent, but overall
  * it behaves as you would expect. See docs for more details.
  *
  * Note: If you DO provide initialContext, its parentNode MUST always
  * be the same `element` that you apply this Modifier to.
  *
  * Like an element, a dynamic inserter has one identity and one placement: placing it
  * again moves it. Its slotted views ([[withSlotName]]) share that identity
  * ([[DynamicInserter.Core]]), so e.g. `Slot("p")(inserter)` and `inserter` are the
  * same item, differing only in the slot.
  */
class DynamicInserter private (
  private val core: DynamicInserter.Core,
  slotName: String | Unit
) extends DiffableInserter with Slottable[DynamicInserter] {

  // #TODO[Cleanup] – this is not used in Laminar, only in tests. Do we need it?
  /** Exposed for tests: run this inserter's logic directly on `ctx`.
    *
    * #Warning: make sure to cancel the returned subscription when it's time.
    */
  private[laminar] def unsafeRenderInContext(ctx: InsertContext, owner: Owner): Subscription = {
    core.insertFn(ctx, owner)
  }

  /** Like any other placement, this places our group (see [[createGroup]] and
    * [[NestedGroup.moveTo]]) – right after the spot's sentinel, as the spot's only content
    * item. As a group under the spot's sentinel, it stops and resumes with the spot on its
    * own, keeping its content.
    *
    * When the spot gets a new instance on every mount (`onMountInsert(_ => child <-- s)`),
    * the new instance takes over the previous one's content (see [[NestedGroup.TakeOverGroup]]).
    */
  override private[laminar] def renderOnMount(ctx: InsertContext): Unit = {
    val spotSentinelRef = ctx.sentinelNode.ref
    val parent = ctx.currentParentNode
    core.nestedGroupOpt.fold {
      // This dynamic inserter has no nested group yet. Create one that takes over:
      //  - If we previously rendered another dynamic inserter in this spot, its group,
      //    with its content.
      //  - Otherwise, the spot's own content (static nodes, if any).
      val newGroupPlacement = ctx.ownedContentMapItemForNode(spotSentinelRef.nextSibling) match {
        case prev: DynamicInserter => NestedGroup.TakeOverGroup(prev.releaseGroup()) // #Note: side effect
        case _ => NestedGroup.TakeOverContent(ctx)
      }
      createGroup(
        parent = parent,
        owner = ctx.sentinelNode,
        placement = newGroupPlacement,
        newSlotName = slotName, // as-is, because the spot adds no slot
        asListItem = false
      )
      // We took over the spot's previous content, so it's all inside our span now, and nothing
      // else is left to remove – this just records our group in the spot.
      ctx.removeAllContent(keepItem = this, nextInserterType = InserterType.SimpleType)
    } { group =>
      // Before moving in, so that the spot's previous content unmounts before ours mounts.
      // If our group is somewhere in that content (even nested in a previous item), it's kept.
      ctx.removeAllContent(keepItem = this, nextInserterType = InserterType.SimpleType)
      // If we're in place already, this takes us into the spot (we may have been placed here
      // by its parent element), in our slot (we may be another slotted view), without DOM work.
      group.moveTo(
        newParent = parent,
        newOwner = ctx.sentinelNode,
        afterRefOpt = spotSentinelRef,
        newSlotName = slotName, // as-is, because the spot adds no slot
        insertAsListItem = false
      )
    }
  }

  /** Because [[DynamicInserter]]-s can use [[NestedGroup]]-s
    * when they're rendered as items in a `children <--` list,
    * we need to also use [[NestedGroup]]-s when rendering them
    * plainly, to keep a consistent rendering path that manages
    * state and subscriptions in one place. This ensures that
    * these inserters remain moveable between arbitrary contexts,
    * specifically between nested `children <--` contexts and
    * plain child contexts.
    */
  override def apply(element: ReactiveElement.Base): Unit = {
    // Append to the end of the element.
    val afterRefOpt: js.UndefOr[dom.Node] = {
      val lastChild = element.ref.lastChild
      ew.Null.asUndefined(lastChild)
    }
    createOrMoveGroup(
      parent = element,
      owner = element,
      afterRefOpt = afterRefOpt,
      newSlotName = slotName, // as-is, because a plain `element` parent adds no slot
      asListItem = false // `children <--` will call .forceTrailingSentinel() if needed
    )
  }

  /** Place our group right after `afterRefOpt` (or append it), creating the group on first
    * placement, or MOVING it seamlessly (no re-mounting) if this inserter already lives
    * somewhere – applied to an element, as a `children <--` list item, or in an
    * `onMountInsert` spot.
    *
    * @return Whether the group was placed – see [[DiffableInserter.addToDynamicList]].
    */
  private def createOrMoveGroup(
    parent: ReactiveElement.Base,
    owner: OwnerNode.Base,
    afterRefOpt: js.UndefOr[dom.Node],
    newSlotName: String | Unit,
    asListItem: Boolean
  ): Boolean = {
    core.nestedGroupOpt.fold(
      ifEmpty = {
        createGroup(
          parent = parent,
          owner = owner,
          placement = afterRefOpt.fold[NestedGroup.InitialPlacement](NestedGroup.Append)(NestedGroup.After(_)),
          newSlotName = newSlotName,
          asListItem = asListItem
        )
      }
    ) { group =>
      group.moveTo(
        newParent = parent,
        newOwner = owner,
        afterRefOpt = afterRefOpt,
        newSlotName = newSlotName,
        insertAsListItem = asListItem
      )
    }
  }

  /** @return Whether the group was created – see [[DiffableInserter.addToDynamicList]]. */
  private def createGroup(
    parent: ReactiveElement.Base,
    owner: OwnerNode.Base,
    placement: NestedGroup.InitialPlacement,
    newSlotName: String | Unit,
    asListItem: Boolean
  ): Boolean = {
    // The only DOM operation that could fail here is placing the leading sentinel,
    // so we check its reference node before the group adopts any content.
    if (placement.afterRef.forall(NestedGroup.canInsertAfterRef(parent, _))) {
      core.nestedGroupOpt = new NestedGroup(
        sentinelNode = core.sentinelNode,
        insertFn = core.insertFn
      )(
        initialParent = parent,
        initialOwner = owner,
        initialPlacement = placement,
        initiallyRequiresTrailingSentinel = asListItem,
        initialSlotName = newSlotName
      )
      true
    } else {
      false
    }
  }

  /** Forget our group, for another inserter's group to take it over in place –
    * see [[NestedGroup.TakeOverGroup]]. We're no longer placed anywhere after that.
    * Precondition: our sentinel is in the DOM, so our group exists.
    */
  private def releaseGroup(): NestedGroup = {
    val group = core.nestedGroupOpt.getOrElse(
      throw new Exception("Can not release group: nested group not found. This is a bug in Laminar.")
    )
    core.nestedGroupOpt = js.undefined
    group
  }

  override def withSlotName(newSlotName: String): DynamicInserter = {
    new DynamicInserter(core, newSlotName)
  }

  override private[laminar] def applySlot(
    debugParent: ParentNode.Base,
    listSlotName: String | Unit
  ): Unit = {
    // Own slot wins over the destination list's slot (innermost `Slot` wins).
    core.nestedGroupOpt.foreach(_.applySlot(slotName.orElse(listSlotName)))
  }

  // -- Nested groups support --

  override private[laminar] val stableFirstNode: dom.Node = core.sentinelNode.ref

  override private[laminar] def lastNode: dom.Node = {
    core.nestedGroupOpt
      .map(_.lastNode)
      .getOrElse(throw new Exception("Can not get lastNode: nested group not found. This is a bug in Laminar."))
  }

  override private[laminar] def addToDynamicList(
    parent: ReactiveElement.Base,
    listSentinelNode: SentinelNode,
    afterRef: dom.Node,
    listSlotName: String | Unit
  ): Boolean = {
    // Own slot wins over the destination list's slot (innermost `Slot` wins).
    val newSlotName = slotName.orElse(listSlotName)
    // On first placement, or re-placement after our group was torn down (e.g. a list
    // re-emits this inserter after another list stole it and removed it), there is no content
    // to move, so we render and mount afresh.
    // Note: A move from another place takes the group's span out of that place's walked
    //       region, so when the previous list later reconciles it never revisits this
    //       inserter – it does NOT call `removeFromDynamicList` on it. This list manages
    //       the inserter now.
    createOrMoveGroup(
      parent = parent,
      owner = listSentinelNode,
      afterRefOpt = afterRef,
      newSlotName = newSlotName,
      asListItem = true // trailing sentinel is required for list items
    )
  }

  override private[laminar] def transferToOwner(owner: OwnerNode.Base): Unit = {
    core.nestedGroupOpt.foreach(_.leadingSentinel.transferToOwner(owner))
  }

  override private[laminar] def isOwnedBy(owner: OwnerNode.Base): Boolean = {
    core.sentinelNode.isOwnedBy(owner)
  }

  override private[laminar] def removeFromDynamicList(
    parent: ReactiveElement.Base,
    keepNestedItem: dom.Node => Boolean,
    newKeptItemOwner: OwnerNode.Base
  ): Unit = {
    val group = core.nestedGroupOpt.getOrElse(
      throw new Exception("Can not removeFromDynamicList: nested group not found (addToDynamicList was not called first). This is a bug in Laminar.")
    )
    if (group.leadingSentinel.ref.parentNode == parent.ref) {
      // This list still hosts the group's span – a genuine removal – #Note: probably – see below
      group.removeFromParent(keepNestedItem, newKeptItemOwner)
      core.nestedGroupOpt = js.undefined
    } else {
      // The group was already moved to a different parent, stolen by its new host, so there is
      // nothing to remove here (like DomApi.removeChild is a no-op when the parent no longer
      // contains the child).
      // #Note: stealing can also happen without changing parent!
      //  1. Thieving dynamic inserter could be a sibling of the original parent dynamic inserter
      //  2. Thieving DYNAMIC inserter could be a CHILD of the original parent dynamic inserter
      //      - even though there's logical (inserter) nesting, in the DOM, there is no extra
      //        nesting, so the parents match.
      // In both cases, we avoid the problem by not calling `removeFromDynamicList`:
      //  1. The stolen node would be out of bounds of the original parent inserter in the DOM,
      //     so we would not reach it through iteration in `updateChildren`... I think...
      //  2. In `updateChildren` we basically only walk over the `stableFirstNode`-s of inserters,
      //     calling those inserters' methods to manage their nodes inside. So we wouldn't call
      //     `removeFromDynamicList` directly from `updateChildren` on a node that now sits inside
      //     a child dynamic inserter – managing that node is now delegated to that child.
    }
  }

}

object DynamicInserter {

  /** The identity and placement state shared by an inserter and all of its slotted views.
    *
    * We do want to share this between both slotted and non-slotted versions of this inserter,
    * so that if we call `inserter.withSlotName(...)`, we reuse the sentinel node and access
    * the same nestedGroupOpt, allowing for correct, seamless transitions when switching
    * between slotted and unslotted versions of this inserter.
    */
  final private[inserters] class Core(
    val insertFn: (InsertContext, Owner) => Subscription
  ) {

    val sentinelNode: SentinelNode = new SentinelNode

    /** Defined while the inserter is placed as a group – see [[NestedGroup]]. */
    var nestedGroupOpt: js.UndefOr[NestedGroup] = js.undefined
  }

  // --

  /** @param insertFn Called every time this inserter is mounted. */
  def apply(
    insertFn: (InsertContext, Owner) => Subscription,
    slotName: String | Unit
  ): DynamicInserter = {
    new DynamicInserter(new Core(insertFn), slotName)
  }
}
