package com.trilink.app

import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** Shares live scan results between windows in the same task. */
internal class RadioTaskModels {
    private class TaskStore : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        var leases = 0
    }

    private val tasks = mutableMapOf<Int, TaskStore>()

    fun acquire(taskId: Int): ViewModelStoreOwner =
        tasks.getOrPut(taskId, ::TaskStore).also { it.leases++ }

    fun release(taskId: Int) {
        val task = tasks.getValue(taskId)
        task.leases--
        if (task.leases == 0) {
            tasks.remove(taskId)
            task.viewModelStore.clear()
        }
    }
}

// This lease survives configuration changes with its Activity's ViewModelStore.
internal class RadioTaskLease : ViewModel() {
    private var models: RadioTaskModels? = null
    private var taskId = 0
    private var owner: ViewModelStoreOwner? = null

    fun attach(application: TriLinkApplication, id: Int): ViewModelStoreOwner =
        owner ?: application.radioTaskModels.acquire(id).also {
            models = application.radioTaskModels
            taskId = id
            owner = it
        }

    override fun onCleared() {
        models?.release(taskId)
    }
}

internal fun ComponentActivity.radioViewModels(): ViewModelProvider {
    val app = application as TriLinkApplication
    val owner = ViewModelProvider(this)[RadioTaskLease::class.java].attach(app, taskId)
    return ViewModelProvider(owner, ViewModelProvider.AndroidViewModelFactory.getInstance(app))
}
