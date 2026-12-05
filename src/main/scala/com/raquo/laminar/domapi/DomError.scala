package com.raquo.laminar.domapi

/** An error that Laminar reports (see `DomApi.shouldReportDomErrors`) when the DOM refuses an
  * operation, or when Laminar refuses or adjusts one, or finds the DOM in an unexpected state.
  *
  * The message is `<kind>: <description>`.
  *
  * @param kind        For refusals, the name of the `DOMException` that the DOM throws (or
  *                    would throw), e.g. [[DomError.HierarchyRequestError]]. Otherwise,
  *                    one of Laminar's own kinds, see [[DomError]]'s companion object.
  * @param description The operation, the nodes involved, and what went wrong.
  */
final class DomError(
  val kind: String,
  val description: String
) extends Exception(s"$kind: $description")

object DomError {

  // -- Kinds named after `DOMException` names --

  /** Placing a node into itself or its own descendant, or an inserter into its own content. */
  val HierarchyRequestError: String = "HierarchyRequestError"

  /** The reference node (or the node to replace) is not a child of the parent. */
  val NotFoundError: String = "NotFoundError"

  // -- Laminar's own kinds --

  /** `children.command <-- Insert` got an index outside of its span, and clamped it. */
  val IndexOutOfBounds: String = "IndexOutOfBounds"

  /** An inserter was asked to act on a node that's not its content anymore. */
  val NotOwnContent: String = "NotOwnContent"

  /** An inserter's trailing sentinel is not after its content, in its parent, anymore,
    * e.g. because something outside of Laminar moved or removed it.
    */
  val MisplacedSentinel: String = "MisplacedSentinel"

  /** An inserter found a node in its span that something outside of Laminar put there.
    * Only reported if you register [[DomTree.untrackedNodeDomErrorCallback]].
    */
  val UntrackedNode: String = "UntrackedNode"

  /** A derived style prop like `width.calc` or `color.cssVar` got a value that it can't
    * safely put into its CSS function, so Laminar kept the style's previous value.
    */
  val InvalidStyleValue: String = "InvalidStyleValue"
}
