package com.proptit.baseapp.common.adapter

/**
 * An interface for classes that have a stable identifier.
 *
 * This interface is useful for classes that need to be identified across different
 * instances or over time, such as items in a list that can be reordered or updated.
 *
 * The stable identifier should be unique within the context in which it is used.
 * For example, if you have a list of items, each item should have a unique stableId.
 *
 * The stable identifier should also be consistent across different instances of the
 * same object. For example, if you save an object to a database and then retrieve
 * it later, it should have the same stableId.
 */
interface HasStableId {
    val stableId: Long
}