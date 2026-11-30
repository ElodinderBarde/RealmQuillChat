package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.usecase.Audience
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.Connection
import ch.elodin.realmquill.chat.usecase.ProblemKind

// Display texts of the use case results; the texts themselves are in res/values/strings.xml.

@Composable
fun problemText(problem: ChatProblem): String = when (problem.kind) {
    ProblemKind.INVALID_SERVER_ADDRESS -> stringResource(R.string.problem_invalid_server)
    ProblemKind.NETWORK -> stringResource(R.string.problem_network)
    ProblemKind.DENIED -> stringResource(R.string.problem_denied)
    ProblemKind.REJECTED -> problem.detail ?: stringResource(R.string.problem_server)
    ProblemKind.SERVER -> stringResource(R.string.problem_server)
}

@Composable
fun connectionText(connection: Connection): String = stringResource(
    when (connection) {
        Connection.CONNECTING -> R.string.status_connecting
        Connection.CONNECTED -> R.string.status_connected
        Connection.WAITING -> R.string.status_waiting
    },
)

@Composable
fun audienceText(audience: Audience): String = when (audience) {
    Audience.All -> stringResource(R.string.audience_all)
    is Audience.Only -> {
        val you = stringResource(R.string.audience_you)
        val names = if (audience.includesReader) listOf(you) + audience.otherNames else audience.otherNames
        stringResource(R.string.audience_only, names.joinToString(", "))
    }
}
