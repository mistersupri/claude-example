package com.example.routines

import android.app.Activity
import android.os.Bundle
import com.example.routines.data.Store
import com.example.routines.engine.Engine

/** Invisible activity: launcher shortcuts point here to run a routine and vanish. */
class RunRoutineActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Store.get(intent.getStringExtra(EXTRA).orEmpty())?.let { Engine.run(this, it, "Home shortcut") }
        finish()
    }

    companion object { const val EXTRA = "routine_id" }
}
