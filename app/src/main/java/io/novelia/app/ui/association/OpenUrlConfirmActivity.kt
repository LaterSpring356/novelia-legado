package io.novelia.app.ui.association

import android.os.Bundle
import io.novelia.app.base.BaseActivity
import io.novelia.app.databinding.ActivityTranslucenceBinding
import io.novelia.app.utils.showDialogFragment
import io.novelia.app.utils.viewbindingdelegate.viewBinding

class OpenUrlConfirmActivity :
    BaseActivity<ActivityTranslucenceBinding>() {

    override val binding by viewBinding(ActivityTranslucenceBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringExtra("uri")?.let {
            val mimeType = intent.getStringExtra("mimeType")
            val sourceOrigin = intent.getStringExtra("sourceOrigin")
            val sourceName = intent.getStringExtra("sourceName")
            showDialogFragment(OpenUrlConfirmDialog(it, mimeType, sourceOrigin, sourceName))
        } ?: finish()
    }

}

