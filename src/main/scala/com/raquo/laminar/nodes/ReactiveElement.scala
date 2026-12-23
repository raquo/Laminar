package com.raquo.laminar.nodes

import com.raquo.airstream.core._
import com.raquo.airstream.eventbus.{EventBus, WriteBus}
import com.raquo.airstream.ownership.{DynamicOwner, DynamicSubscription, Subscription}
import com.raquo.ew.JsArray
import com.raquo.laminar.api.L
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.keys.{CompositeKey, EventProcessor, SimpleKey}
import com.raquo.laminar.lifecycle.MountContext
import com.raquo.laminar.modifiers.{EventListener, Modifier}
import com.raquo.laminar.tags.Tag
import org.scalajs.dom

import scala.scalajs.js

trait ReactiveElement[+Ref <: dom.Element]
extends ReactiveChildNode[Ref]
with ParentNode[Ref] {

  // #TODO[API] Do we actually need this? What for?
  private var maybeEventListeners: js.UndefOr[JsArray[EventListener.Base]] = js.undefined

  private[laminar] def foreachEventListener(f: EventListener.Base => Unit): Unit = {
    maybeEventListeners.foreach(_.forEach(f))
  }

  /** Note: Only call this after checking that this element doesn't already have this listener */
  private[laminar] def addEventListener(
    listener: EventListener.Base,
    unsafePrepend: Boolean
  ): Unit = {
    if (maybeEventListeners.isEmpty) {
      maybeEventListeners = JsArray[EventListener.Base](listener)
    } else if (unsafePrepend) {
      maybeEventListeners.get.unshift(listener)
    } else {
      maybeEventListeners.get.push(listener)
    }
  }

  /** Note: Only call this after checking that this element currently has this listener */
  private[laminar] def removeEventListener(index: Int): Unit = {
    maybeEventListeners.foreach { eventListeners =>
      eventListeners.splice(index, deleteCount = 1)
    }
  }

  /** @return -1 if not found */
  private[laminar] def indexOfEventListener(listener: EventListener.Base): Int = {
    maybeEventListeners.fold(ifEmpty = -1) { eventListeners =>
      var found: Boolean = false
      var ix = 0
      while (!found && ix < eventListeners.length) {
        if (eventListeners(ix) == listener) {
          found = true
        } else {
          ix += 1
        }
      }
      if (found) ix else -1
    }
  }

  /** This structure keeps track of reasons for including a given item for a given composite key.
    * For example, this remembers which modifiers have previously added which className.
    *
    * We need this to avoid interference in cases when two modifiers want to add the same
    * class name (e.g.) and one of those subsequently does not want to add that class name
    * anymore. Without this structure, the element would end up without that class name even
    * though one modifier still wants it added.
    *
    * Structure:
    *
    * {{{
    * Map(
    *   cls: List(
    *     "always" -> null,
    *     "present" -> null,
    *     "classes" -> null,
    *     "class1" -> modThatWantsClass1Set,
    *     "class1" -> anotherModThatWantsClass1Set,
    *     "class2" -> modThatWantsClass2Set
    *   ),
    *   rel: List( ... )
    * )
    * }}}
    *
    * Note that `mod` key can be null if the mod is not reactive, e.g. in the simple case of `cls` := "always"
    * This is to avoid keeping the mod in memory after it has served its purpose.
    *
    * Note that this structure can have redundant items (e.g. class names) in it, they are filtered out when writing to the DOM
    */
  private var _compositeValues: Map[CompositeKey[?, this.type], List[(String, Modifier.Any)]] =
    Map.empty

  private[laminar] def compositeValueItems(
    prop: CompositeKey[?, this.type],
    reason: Modifier.Any
  ): List[String] = {
    _compositeValues
      .getOrElse(prop, Nil)
      .collect { case (item, r) if r == reason => item }
  }

  private[laminar] def updateCompositeValue(
    key: CompositeKey[?, this.type],
    reason: Modifier.Any,
    addItems: List[String],
    removeItems: List[String]
  ): Unit = {
    val keyItemsWithReason = _compositeValues.getOrElse(key, Nil)
    val itemHasAnotherReason = (item: String) => {
      // #Note null reason is shared among all static modifiers to avoid keeping a reference to them
      keyItemsWithReason.exists(t => t._1 == item && (t._2 != reason || reason == null))
    }

    val itemsToAdd = addItems.distinct
    val itemsToRemoveFromDom = removeItems.filterNot(itemHasAnotherReason)
    val newItems = keyItemsWithReason
      .filterNot(t => removeItems.contains(t._1) && t._2 == reason) ++ itemsToAdd.map((_, reason))

    val nextDomValue = key.codec.encodeUpdated(
      domValue = key.getRawDomValue(this),
      removeItems = itemsToRemoveFromDom,
      addItems = itemsToAdd.filterNot(itemHasAnotherReason)
    )

    // 1. Update Laminar's internal structure
    _compositeValues = _compositeValues.updated(key, newItems)

    // 2. Write desired state to the DOM
    // #Note this logic is compatible with third parties setting classes on Laminar elements
    //  using raw JS methods as long as they don't remove classes managed by Laminar or add
    //  classes that were also added by Laminar.
    key.setRawDomValue(this, nextDomValue)
  }

  val tag: Tag[ReactiveElement[Ref]]

  def eventListeners: List[EventListener.Base] = {
    maybeEventListeners.map(_.asScalaJs.toList).getOrElse(Nil)
  }

  /** Create and get a stream of events on this node */
  def events[Ev <: dom.Event, Out](
    prop: EventProcessor[Ev, Out]
  ): EventStream[Out] = {
    val eventBus = new EventBus[Out]
    val listener = new EventListener[Ev, Out](
      prop,
      eventBus.writer.onNext
    )
    listener(this)
    eventBus.events
  }

  /** Select the entire contents of this element, the way browser selects text.
    *  - For input and textarea elements, this also focuses the element.
    *
    * Text selection only makes sense if the element is mounted – otherwise
    * calling select() won't do anything.
    *
    * See also: [[com.raquo.laminar.api.L.onMountSelect]]
    *
    * @param asyncDelay if enabled, the selection logic runs after a setTimeout(0).
    *                   This is useful e.g. in onMountSelect, where we typically want
    *                   any other Laminar subscriptions like `value <--` and
    *                   `text <--` to initialize and populate the contents of the
    *                   element before we try to select() those contents.
    *                   If the content of your element is already populated before
    *                   you call select(), you can safely pass asyncDelay = false.
    */
  def select(asyncDelay: Boolean): Unit = {
    def doSelect(): Unit = {
      if (ReactiveElement.isActive(this)) {
        this.ref match {
          case input: dom.html.Input =>
            input.select()
          case textArea: dom.html.TextArea =>
            textArea.select()
          case el =>
            val range = dom.document.createRange()
            range.selectNodeContents(el)
            val selection = dom.window.getSelection()
            selection.removeAllRanges()
            selection.addRange(range)
        }
      }
    }
    if (asyncDelay)
      js.timers.setTimeout(0)(doSelect())
    else
      doSelect()
  }

  // @TODO[Performance] Review scala.js generated code for single-element use case.
  //  - I would like to also have a `def amend(mod: Modifier[this.type])` method
  //  - but then SyntaxSpec / "amend on inlined element" test will fail. Check in Dotty later.
  //  - not a big deal but lame
  def amend(mods: Modifier[this.type]*): this.type = {
    Transaction.onStart.shared {
      mods.foreach(mod => mod(this))
      this
    }
  }

  def amendThis(makeMod: this.type => Modifier[this.type]): this.type = {
    val mod = makeMod(this)
    mod(this)
    this
  }

  private[laminar] def onBoundKeyUpdater(key: SimpleKey[?, ?, ?]): Unit

  /** The `slot` attribute that was applied to this element using [[Slot.apply]], if any.
    * We keep track of this to be able to unset the slot attribute if moving this element
    * to outside of [[Slot]] later.
    *
    * Note that user can override the slot attribute that was previously set via `Slot()`
    * by using `.amend(slot := "newslot")` or by emitting into `slot <--` AFTER the
    * `Slot()` has applied its slot name. In that case, we call [[forgetAppliedSlotName]]
    * to clear the [[Slot]]-applied slot name, because the Slot doesn't manage it anymore,
    * the user is responsible for managing it now, since they kinda "stole" it.
    *
    * For user vs Slot, it's basically last write wins, as is typical with "stealing".
    */
  private var _appliedSlotName: js.UndefOr[String] = js.undefined

  /** If user explicitly overrides the slot we set via [[Slot]],
    * they manage it now, so we need to forget it.
    */
  private[laminar] def forgetAppliedSlotName(): Unit = {
    _appliedSlotName = js.undefined
  }

  override private[laminar] def applySlot(
    debugParent: ParentNode.Base,
    slotName: js.UndefOr[String]
  ): Unit = {
    slotName.fold {
      // Destination has no slot: clear only that we slot WE applied.
      if (_appliedSlotName.isDefined) {
        // Technically this CAN also clear the `slot` attribute set by the user manually,
        // but only if the user provided conflicting `slot :=` and `Slot()` instructions.
        DomApi.setAttribute(this, L.slot, value = null)
        _appliedSlotName = js.undefined
      }
    } { newSlotName =>
      if (!_appliedSlotName.contains(newSlotName)) {
        DomApi.setAttribute(this, L.slot, newSlotName)
        _appliedSlotName = newSlotName
      }
    }
  }

}

object ReactiveElement {

  type Base = ReactiveElement[dom.Element]

  @inline def bindFn[V](
    element: ReactiveElement.Base,
    observable: Observable[V]
  )(
    onNext: V => Unit
  ): DynamicSubscription = {
    DynamicSubscription.subscribeFn(element.dynamicOwner, observable, onNext)
  }

  @inline def bindObserver[V](
    element: ReactiveElement.Base,
    observable: Observable[V]
  )(
    observer: Observer[V]
  ): DynamicSubscription = {
    DynamicSubscription.subscribeObserver(element.dynamicOwner, observable, observer)
  }

  @inline def bindSink[V](
    element: ReactiveElement.Base,
    observable: Observable[V]
  )(
    sink: Sink[V]
  ): DynamicSubscription = {
    DynamicSubscription.subscribeSink(element.dynamicOwner, observable, sink)
  }

  @inline def bindBus[V](
    element: ReactiveElement.Base,
    eventStream: EventStream[V]
  )(
    writeBus: WriteBus[V]
  ): DynamicSubscription = {
    DynamicSubscription.subscribeBus(element.dynamicOwner, eventStream, writeBus)
  }

  /** #Note: Unsafe because you must make sure that the Subscription created by
    *  the `subscribe` callback is not killed externally. Otherwise, when the
    *  DynamicSubscription decides to kill it, the already-killed Subscription
    *  will throw an exception.
    */
  @inline def bindSubscriptionUnsafe[El <: ReactiveElement.Base](
    element: El
  )(
    subscribe: MountContext[El] => Subscription
  ): DynamicSubscription = {
    DynamicSubscription.unsafe(
      element.dynamicOwner,
      owner => subscribe(new MountContext[El](element, owner))
    )
  }

  @inline def bindCallback[El <: ReactiveElement.Base](
    element: El
  )(
    activate: MountContext[El] => Unit
  ): DynamicSubscription = {
    DynamicSubscription.subscribeCallback(
      element.dynamicOwner,
      owner => activate(new MountContext[El](element, owner))
    )
  }

  /** Bind subscription such that it will appear first in the list of dynamicOwner's subscriptions.
    * Be careful, use wisely. If you're using this for events, make sure that the listeners in the
    * DOM (and also the `maybeEventListeners` array) are in the same order.
    */
  private[laminar] def unsafeBindPrependSubscription[El <: ReactiveElement.Base](
    element: El
  )(
    subscribe: MountContext[El] => Subscription
  ): DynamicSubscription = {
    DynamicSubscription.unsafe(
      element.dynamicOwner,
      owner => subscribe(new MountContext[El](element, owner)),
      prepend = true
    )
  }

  // @TODO Maybe later. Wanted to make a seqToBinder.
  // @inline def bindCombinedSubscription[El <: ReactiveElement.Base](
  //   element: El
  // )(
  //   subscriptions: DynamicOwner => collection.Seq[DynamicSubscription]
  // ): DynamicSubscription = {
  //   DynamicSubscription.combine(element.dynamicOwner, subscriptions)
  // }

  /** Whether this element is mounted, unmounted, or in the process of
    * switching between those two states.
    */
  def activationState(element: ReactiveElement.Base): DynamicOwner.ActivationState = {
    element.dynamicOwner.activationState
  }

  /** Whether this element is currently mounted
    * (i.e. its subscriptions are currently active).
    *
    * Note: Also true while it's being mounted or unmounted.
    *       Use [[activationState]] if you need to tell those apart.
    */
  def isActive(element: ReactiveElement.Base): Boolean = {
    element.dynamicOwner.maybeCurrentOwner.isDefined
  }

  /** You should not need this, we're just exposing this for testing.
    *
    * @param includeInserters Whether to also count the subscriptions owned by the element's
    *                         inserters (at any nesting depth): an inserter's sentinel owns the
    *                         inserter's own subscription, and its content's pilot subscriptions.
    */
  def numDynamicSubscriptions(
    element: ReactiveElement.Base,
    includeInserters: Boolean
  ): Int = {
    var num = element.dynamicOwner.numSubscriptions
    if (includeInserters) {
      // Inserters have no element of their own, so the sentinels of all of the element's
      // inserters, including nested ones, are its direct children.
      var childRef = element.ref.firstChild
      while (childRef != null) {
        SentinelNode.findExistingInRef(childRef).foreach(num += _.dynamicOwner.numSubscriptions)
        childRef = childRef.nextSibling
      }
    }
    num
  }

  /** Transform tag name obtained from the DOM to match the tag name
    * that we would have defined for it in HtmlTags / SvgTags.
    *
    * Basically this just means lower-casing HTML tag names, e.g.
    * transforming "DIV" returned from the DOM to "div", taking care
    * to avoid mangling custom element tag names.
    */
  def normalizeTagName(element: dom.Element): String = {
    val rawTagName = element.tagName
    val isCustomElement = rawTagName.contains("-")
    if (isCustomElement) {
      rawTagName // Don't touch tag names of custom elements
    } else {
      rawTagName.toLowerCase
    }
  }
}
