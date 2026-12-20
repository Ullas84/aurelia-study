package com.aurelia.study.data.workspace

import kotlinx.coroutines.sync.Mutex

/**
 * Serialises read-modify-write cycles on data/index.json across repositories,
 * so an import and a deadline edit cannot overwrite each other.
 */
object WorkspaceIndexLock {
    val mutex = Mutex()
}
