package com.example.problem.domain.feed

import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

object FeedUseCase {
    fun refresh() {
        GlobalScope.launch {
            println("refresh")
        }
    }
}
