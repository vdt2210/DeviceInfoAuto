package com.deviceinfo.auto

/** Serializes an asynchronous register/remove pair across host lifecycle transitions. */
internal class AsyncRegistrationGate {
    enum class State { IDLE, REQUESTING, ACTIVE, REMOVING }
    enum class Operation { NONE, REQUEST, REMOVE }

    var state: State = State.IDLE
        private set
    var wantsActive: Boolean = false
        private set

    fun activate(): Operation {
        wantsActive = true
        if (state != State.IDLE) return Operation.NONE
        state = State.REQUESTING
        return Operation.REQUEST
    }

    fun deactivate(): Operation {
        wantsActive = false
        if (state != State.ACTIVE) return Operation.NONE
        state = State.REMOVING
        return Operation.REMOVE
    }

    fun requestSucceeded(): Operation {
        check(state == State.REQUESTING)
        return if (wantsActive) {
            state = State.ACTIVE
            Operation.NONE
        } else {
            state = State.REMOVING
            Operation.REMOVE
        }
    }

    fun requestFailed(): Operation {
        check(state == State.REQUESTING)
        state = State.IDLE
        return Operation.NONE
    }

    fun removalFinished(): Operation {
        check(state == State.REMOVING)
        state = State.IDLE
        if (!wantsActive) return Operation.NONE
        state = State.REQUESTING
        return Operation.REQUEST
    }
}

/** Invalidates delayed callbacks whenever their owner stops or starts a new generation. */
internal class ActiveGenerationGate {
    private var generation = 0L
    private var active = false

    fun start(): Long {
        active = true
        generation++
        return generation
    }

    fun stop() {
        active = false
        generation++
    }

    fun isCurrent(token: Long): Boolean = active && generation == token
    fun isActive(): Boolean = active
}
