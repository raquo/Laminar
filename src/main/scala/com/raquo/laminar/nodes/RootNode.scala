package com.raquo.laminar.nodes

import com.raquo.airstream.core.Transaction
import com.raquo.airstream.ownership.DynamicOwner.ActivationState
import com.raquo.laminar.domapi.DomApi
import org.scalajs.dom

import scala.scalajs.js

/** RootNode will mount itself (and the child) if the container node
  * is attached to the DOM at RootNode initialization time.
  *
  * Note: RootNode does not receive any outside notifications about
  * the container being attached or detached from the DOM.
  *
  * If you are trying to create a Laminar RootNode inside a
  * React.js component, make sure to call:
  *  - mount() when componentDidMount is due, and
  *  - unmount() when componentWillUnmount is due.
  *
  * Other libraries' integration follows the same principle.
  *
  * #TODO[Scala3] The dom.Node type should be `dom.Element | dom.ShadowRoot`,
  *  but that is not possible in Scala 2.
  */
class RootNode(
  val container: dom.Node,
  val child: ReactiveElement.Base
) extends ParentNode[dom.Node] {

  if (container == null) {
    throw new Exception("Unable to mount Laminar RootNode into a null container. See https://laminar.dev/documentation#waiting-for-the-dom-to-load")
  }

  if (!DomApi.raw.isDescendantOf(container, dom.document)) {
    throw new Exception("Unable to mount Laminar RootNode into an unmounted container. See https://laminar.dev/documentation#rendering")
  }

  /** When we create a Root, we don't want to create a new DOM node, we want to
    * use a reference to an existing node, the container.
    */
  final override val ref: dom.Node = container

  mount()

  /** Note: If this root is already mounted, this does nothing, except send an error to
    * Airstream's unhandled errors.
    *
    * @throws Exception if called while this root is deactivating, e.g. from an unmount hook.
    *
    * @return Whether child was successfully mounted by this call. Also `false` if this root
    *         was unmounted again while mounting, e.g. by an observer of an event emitted on
    *         start.
    */
  def mount(): Boolean = {
    dynamicOwner.activationState match {
      case ActivationState.Inactive =>
        // Mounting `child` can emit events, e.g. `EventStream.fromValue(1) --> observer`.
        // `shared` delays them until this block is done. Otherwise, such an observer
        // could call `unmount()` while `child` is only partially mounted.
        val appended = Transaction.onStart.shared {
          dynamicOwner.activate()
          DomApi.appendChild(
            parent = this,
            owner = this,
            child = child,
            slotName = js.undefined
          )
        }
        // An observer of the events mentioned above might have already called `unmount()`,
        // so we need to check dynamicOwner state.
        appended && dynamicOwner.maybeCurrentOwner.isDefined
      case _ =>
        // We don't touch the DOM in these cases:
        //  - Active: already mounted, so this only reports the error.
        //  - Activating: another `mount()` call is in progress, and will add `child` when
        //    this root is activated, so this only reports the error.
        //  - Deactivating: this throws, because we can't mount while unmounting.
        dynamicOwner.activate()
        false
    }
  }

  /** Note: If this root is already unmounted, or is currently unmounting, this does
    * nothing, except send an error to Airstream's unhandled errors.
    *
    * #TODO[Bug] Don't call this from a mount hook, or from an observer of a signal's
    *  initial value, which runs at the same time. It usually doesn't throw there,
    *  because child is mounted after this root is activated, but child isn't unmounted
    *  properly: a misleading error is reported, and the next [[mount]] runs child's mount
    *  hooks before adding it to the DOM. This is a known bug, not intended behaviour.
    *
    * @throws Exception if called while this root is activating.
    *
    * @return Whether child was successfully unmounted by this call. Also `false` if this
    *         root was mounted again while unmounting, e.g. by an observer of an event
    *         emitted in the unmount callback.
    */
  def unmount(): Boolean = {
    dynamicOwner.activationState match {
      case ActivationState.Active(_) =>
        // Unmount hooks can emit events, e.g. into an `EventBus`. `shared` delays them
        // until this block is done. Otherwise, an observer could mount `child` again,
        // here or in another root, and then we would remove it from the DOM.
        val removed = Transaction.onStart.shared {
          dynamicOwner.deactivate()
          DomApi.removeChild(parent = this, child = child)
        }
        // An observer of those events might have already called `mount()`
        removed && dynamicOwner.maybeCurrentOwner.isEmpty
      case _ =>
        // We don't touch the DOM in these cases:
        //  - Inactive: already unmounted, so this only reports the error.
        //  - Deactivating: another `unmount()` call is in progress, and will remove `child`
        //    after running the unmount hooks, so this only reports the error.
        //  - Activating: this throws, because we can't unmount while mounting.
        dynamicOwner.deactivate()
        false
    }
  }

}
