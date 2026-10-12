package co.quis.flutter_contacts.blockednumbers.impl

import android.content.Context
import android.provider.BlockedNumberContract
import co.quis.flutter_contacts.common.BaseHandler
import com.kluivert.contactskit.shim.MethodCall
import com.kluivert.contactskit.shim.MethodChannel
import java.util.concurrent.ExecutorService

class IsBlockedImpl(
    context: Context,
    executor: ExecutorService,
) : BaseHandler(context, executor) {
    // Refused unless the app is the default dialer/SMS app (documented as security_error).
    override val securityErrorCode = "security_error"

    override fun handleImpl(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        val number = call.argument<String>("number")!!
        val isBlocked = BlockedNumberContract.isBlocked(context, number)
        postResult(result, isBlocked)
    }
}
