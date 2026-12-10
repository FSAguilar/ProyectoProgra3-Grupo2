package com.upb.vamospues.data.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.upb.vamospues.ui.screens.auth.AuthViewModel

class AuthViewModelFactory(
    private val auth: AuthRepository,
    private val sesion: SesionRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AuthViewModel::class.java))
        return AuthViewModel(auth, sesion) as T
    }
}
