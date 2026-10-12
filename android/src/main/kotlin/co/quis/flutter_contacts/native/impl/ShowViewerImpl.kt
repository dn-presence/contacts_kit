package co.quis.flutter_contacts.native.impl

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import co.quis.flutter_contacts.common.BaseHandler
import com.kluivert.contactskit.shim.ActivityPluginBinding
import com.kluivert.contactskit.shim.MethodCall
import com.kluivert.contactskit.shim.MethodChannel
import java.util.concurrent.ExecutorService

class ShowViewerImpl(
    context: Context,
    executor: ExecutorService,
    private var activityBinding: ActivityPluginBinding?,
) : BaseHandler(context, executor) {
    fun setActivityBinding(binding: ActivityPluginBinding?) {
        activityBinding = binding
    }

    override fun handleImpl(
        call: MethodCall,
        result: MethodChannel.Result,
    ) {
        val contactId = call.argument<String>("contactId")!!
        val uri =
            contactId.toLongOrNull()?.let { ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, it) }
                ?: return postError(result, "Invalid contactId")
        mainHandler.post {
            val intent = Intent(Intent.ACTION_VIEW, uri)
            val activity = activityBinding?.activity
            if (activity != null) {
                activity.startActivity(intent)
            } else {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            postResult(result, null)
        }
    }
}
