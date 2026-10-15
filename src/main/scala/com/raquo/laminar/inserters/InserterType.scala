package com.raquo.laminar.inserters

import com.raquo.laminar.nodes.ChildNode

/** Inserter type is tracked in [[InsertContext.lastInserterType]]
  * and is used to make decisions on trailing sentinel ndoes etc.
  */
sealed abstract class InserterType(
  val needsTrailingSentinel: Boolean
)

object InserterType {

  /** [[ChildrenCommandInserter]] only.
    * It works the same as [[ChildrenType]] – even tracks the
    * content nodes in [[InsertContext.contentMap]], but is
    * tracked as a separate type because when switching to this
    * inserter, we clear the previous content nodes for any
    * OTHER inserter type.
    */
  case object ChildrenCommandType extends InserterType(
    needsTrailingSentinel = true
  )

  /** [[ChildrenInserter]], [[SlottableChildrenInserter]],
    * and potentially anything else that might call
    * [[ChildrenInserter.switchToChildren]] in the future.
    */
  case object ChildrenType extends InserterType(
    needsTrailingSentinel = true
  )

  /** The context holds at most one content item, so it needs no trailing sentinel.
    *
    * Usually that content item is a single node – [[ChildInserter]],
    * [[ChildTextInserter]], [[ChildNode]], [[SlottableChildInserter]],
    * and anything else that calls [[ChildInserter.switchToChild]].
    *
    * But it can also be a [[DynamicInserter]] holding a single [[NestedGroup]] with
    * multiple items in it. Such a group marks its own bounds with its own sentinels,
    * so to its parent context, it's still one item ending at its `lastNode`.
    */
  case object SimpleType extends InserterType(
    needsTrailingSentinel = false
  )
}
