package ch.elodin.realmquill.chat.usecase

enum class ProblemKind {
    INVALID_SERVER_ADDRESS,
    NETWORK,

    /** Token not valid (room closed, new access of the participant). */
    DENIED,

    /** The server refused the input; detail has its reason (for example "name already used"). */
    REJECTED,
    SERVER,
}

/** Reason of a failed action. The UI shows its own text per kind; detail is the text of the server. */
data class ChatProblem(val kind: ProblemKind, val detail: String? = null)

class ChatApiException(val problem: ChatProblem) : Exception(problem.detail ?: problem.kind.name)
