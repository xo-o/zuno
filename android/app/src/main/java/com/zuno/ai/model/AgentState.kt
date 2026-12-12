package com.zuno.ai.model

import androidx.annotation.StringRes
import com.zuno.ai.R

enum class AgentState(val label: String, @param:StringRes val labelRes: Int) {
    DISCONNECTED("Ready to chat", R.string.agent_state_ready),
    CONNECTING("Connecting to LiveKit...", R.string.agent_state_connecting),
    IDLE("Ready to chat", R.string.agent_state_ready),
    LISTENING("Listening to you...", R.string.agent_state_listening),
    THINKING("Thinking...", R.string.agent_state_thinking),
    SPEAKING("Zuno is speaking...", R.string.agent_state_speaking),
}
