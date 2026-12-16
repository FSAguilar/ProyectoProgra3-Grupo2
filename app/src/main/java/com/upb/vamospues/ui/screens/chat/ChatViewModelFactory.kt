package com.upb.vamospues.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.upb.vamospues.data.chat.ChatRepository

class ChatViewModelFactory(
    private val lobbyId: String,
    private val repositorio: ChatRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass == ChatViewModel::class.java)
        @Suppress("UNCHECKED_CAST")
        return ChatViewModel(lobbyId, repositorio) as T
    }
}
