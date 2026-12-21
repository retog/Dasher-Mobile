package com.janmurin.dashermobile.ui

import android.content.ClipboardManager
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.text.method.ScrollingMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.appcompat.widget.SwitchCompat
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.janmurin.dashermobile.HostMode
import com.janmurin.dashermobile.R
import com.janmurin.dashermobile.VoiceMode

/**
 * Aggregates all live [android.view.View] references that make up a Dasher host UI.
 *
 * Created by [DasherHostUi.create] and held by the owning host
 * ([com.janmurin.dashermobile.MainActivity] or
 * [com.janmurin.dashermobile.DasherImeService]).  Views that are only present in one
 * host mode (e.g. [modeSwitch] in APP mode) are nullable.
 *
 * @property root                 The top-level view returned to `setContentView` / `onCreateInputView`.
 * @property canvasView           The [DasherCanvasView] that renders Dasher frames.
 * @property outputView           [android.widget.TextView] displaying the accumulated output text.
 * @property statusView           [android.widget.TextView] showing the current mode/state label.
 * @property modeSwitch           Toggle switch between TOUCH and TILT input; `null` in compact mode
 *                                when the host does not expose tilt controls.
 * @property calibrateButton      Button to calibrate the tilt baseline; `null` when not applicable.
 * @property languageModelSpinner Spinner for selecting the [com.janmurin.dashermobile.LanguageModel]; may be `null`.
 * @property settingsButton       Button that opens [com.janmurin.dashermobile.SettingsActivity]; `null` in IME mode.
 * @property canvasFrame          [android.widget.FrameLayout] that wraps [canvasView] and any overlay views.
 * @property canvasCalibrateButton Calibrate button overlaid on the canvas (visible in TILT+paused state).
 * @property locateButton         Button overlaid on the canvas that moves Dasher to the editor's
 *                                cursor; `null` outside IME mode.
 * @property dictationButton      Button overlaid on the canvas that switches dictation on and off
 *                                ([com.janmurin.dashermobile.VoiceMode.DICTATION]).
 * @property lettersButton        Button overlaid on the canvas that switches moving by spoken
 *                                letters on and off ([com.janmurin.dashermobile.VoiceMode.LETTERS]).
 * @property switchKeyboardButton Button overlaid on the canvas that switches to the next keyboard;
 *                                `null` outside IME mode, hidden unless Android asks the keyboard to
 *                                offer switching.
 * @property numberPadButton      Button overlaid on the canvas that opens [numberPad]; `null`
 *                                outside IME mode.
 * @property numberPad            Pad of digit buttons that covers the canvas while shown; `null`
 *                                outside IME mode.
 * @property keyboardBanner       Hidden banner below the top bar, for setting up Dasher as the
 *                                system keyboard; `null` outside APP mode.
 */
data class DasherHostViews(
    val root: View,
    val canvasView: DasherCanvasView,
    val outputView: TextView,
    val statusView: TextView,
    val modeSwitch: SwitchCompat?,
    val calibrateButton: Button?,
    val languageModelSpinner: Spinner?,
    val settingsButton: View?,
    val canvasFrame: FrameLayout,
    val canvasCalibrateButton: Button,
    val locateButton: ImageView?,
    val dictationButton: ImageView,
    val lettersButton: ImageView,
    val switchKeyboardButton: ImageView?,
    val numberPadButton: TextView?,
    val numberPad: NumberPad?,
    val keyboardBanner: TextView?
) {
    /**
     * Shows which voice mode is on, by the colour of its button.
     *
     * @param mode The mode that is on, or `null` if none is.
     */
    fun showVoiceMode(mode: VoiceMode?) {
        dictationButton.setBackgroundResource(
            if (mode == VoiceMode.DICTATION) R.drawable.button_background_active else R.drawable.button_background
        )
        lettersButton.setBackgroundResource(
            if (mode == VoiceMode.LETTERS) R.drawable.button_background_active else R.drawable.button_background
        )
    }
}

/**
 * Factory object that programmatically builds the complete Dasher host UI.
 *
 * The UI is created entirely in code (no XML layouts) so it can be shared between the
 * standalone [com.janmurin.dashermobile.MainActivity] and the IME
 * [com.janmurin.dashermobile.DasherImeService] with layout differences controlled by
 * [com.janmurin.dashermobile.HostMode].
 */
object DasherHostUi {
    /**
     * Builds and returns all host UI views wrapped in a [DasherHostViews].
     *
     * Callers are responsible for adding [DasherHostViews.root] to a window
     * (`setContentView` in an Activity, or returning it from `onCreateInputView`
     * in an `InputMethodService`).
     *
     * @param context  Android context used to inflate views and resolve resources.
     * @param hostMode Controls layout compactness and which optional controls are included.
     * @return Fully initialised [DasherHostViews].
     */
    fun create(context: Context, hostMode: HostMode): DasherHostViews {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val canvasView = DasherCanvasView(context)
        val outputView = TextView(context).apply {
            text = ""
            textSize = if (hostMode.isCompact) 15f else 18f
            setTextColor(0xFF000000.toInt())
            setBackgroundColor(0xFFFFFFFF.toInt())
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setSingleLine(false)
            maxLines = if (hostMode.isCompact) 2 else 3
            movementMethod = ScrollingMovementMethod()
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    val layout = layout
                    if (layout != null) {
                        val scrollAmount = layout.height - height + totalPaddingTop + totalPaddingBottom
                        if (scrollAmount > 0) {
                            scrollTo(0, scrollAmount)
                        } else {
                            scrollTo(0, 0)
                        }
                    }
                }
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            })
        }

        val statusView = TextView(context).apply {
            text = context.getString(R.string.status_initial)
            textSize = if (hostMode.isCompact) 11f else 12f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF000000.toInt())
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        fun controlLp(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(8)
        }

        fun label(textRes: Int): TextView = TextView(context).apply {
            text = context.getString(textRes)
            setTextColor(0xFFFFFFFF.toInt())
            textSize = if (hostMode.isCompact) 11f else 12f
            layoutParams = controlLp()
        }

        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        statusView.layoutParams = controlLp()
        row1.addView(statusView)

        val modeSwitch = if (hostMode.allowsTiltControls) {
            SwitchCompat(context).apply {
                text = context.getString(R.string.tilt_mode)
                isChecked = false
                setTextColor(0xFFFFFFFF.toInt())
                layoutParams = controlLp()
            }.also(row1::addView)
        } else {
            null
        }

        val calibrateButton = if (hostMode.allowsTiltControls) {
            Button(context).apply {
                text = context.getString(R.string.calibrate)
                isAllCaps = false
                isEnabled = false
                layoutParams = controlLp()
            }.also(row1::addView)
        } else {
            null
        }

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xDD000000.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10))
            addView(row1)
            visibility = View.GONE
        }

        var languageModelSpinner: Spinner? = null

        if (hostMode.isCompact) {
            val row2 = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            languageModelSpinner = Spinner(context).apply {
                minimumWidth = dp(72)
                layoutParams = controlLp()
            }

            row2.addView(label(R.string.language_model))
            row2.addView(languageModelSpinner)
            controls.addView(row2)
        }

        val canvasFrame = FrameLayout(context)
        canvasFrame.addView(
            canvasView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        canvasFrame.addView(
            controls,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )

        val canvasCalibrateButton = Button(context).apply {
            text = context.getString(R.string.calibrate).lowercase()
            isAllCaps = false
            textSize = 16f
            minHeight = dp(50)
            minWidth = dp(124)
            setTextColor(0xFFFFFFFF.toInt())
            background = ResourcesCompat.getDrawable(context.resources, R.drawable.button_background, null)
            typeface = ResourcesCompat.getFont(context, R.font.inter_italic)
            val horizontalPadding = dp(18)
            val verticalPadding = dp(12)
            setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.START
                val margin = dp(16)
                bottomMargin = margin
                leftMargin = margin
            }
            visibility = View.GONE
        }
        canvasFrame.addView(canvasCalibrateButton)

        val locateButton = if (hostMode == HostMode.IME) {
            ImageView(context).apply {
                setImageResource(R.drawable.my_location_24px)
                setColorFilter(0xFFFFFFFF.toInt())
                background = ResourcesCompat.getDrawable(context.resources, R.drawable.button_background, null)
                contentDescription = context.getString(R.string.icon_locate_cursor)
                val padding = dp(10)
                setPadding(padding, padding, padding, padding)
                layoutParams = FrameLayout.LayoutParams(dp(44), dp(44)).apply {
                    gravity = Gravity.TOP or Gravity.START
                    val margin = dp(12)
                    topMargin = margin
                    // Start, not left: in a right-to-left layout the button sits at the right.
                    marginStart = margin
                }
                isClickable = true
                isFocusable = true
                visibility = View.GONE
            }.also(canvasFrame::addView)
        } else {
            null
        }

        // The two voice buttons sit in the canvas's top right corner (top left in a right-to-left
        // layout), one below the other.
        fun voiceButton(iconRes: Int, descriptionRes: Int, row: Int): ImageView = ImageView(context).apply {
            setImageResource(iconRes)
            setColorFilter(0xFFFFFFFF.toInt())
            background = ResourcesCompat.getDrawable(context.resources, R.drawable.button_background, null)
            contentDescription = context.getString(descriptionRes)
            val padding = dp(10)
            setPadding(padding, padding, padding, padding)
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44)).apply {
                gravity = Gravity.TOP or Gravity.END
                val margin = dp(12)
                topMargin = margin + row * dp(52)
                marginEnd = margin
            }
            isClickable = true
            isFocusable = true
        }.also(canvasFrame::addView)

        val dictationButton = voiceButton(R.drawable.mic_24px, R.string.icon_voice_dictation, 0)
        val lettersButton = voiceButton(R.drawable.mic_letters_24px, R.string.icon_voice_letters, 1)

        // The canvas's bottom right corner: the way out to another keyboard, which is the only
        // one where the system offers none of its own (e.g. on the lock screen).
        val switchKeyboardButton = if (hostMode == HostMode.IME) {
            ImageView(context).apply {
                setImageResource(R.drawable.keyboard_24px)
                setColorFilter(0xFFFFFFFF.toInt())
                background = ResourcesCompat.getDrawable(context.resources, R.drawable.button_background, null)
                contentDescription = context.getString(R.string.icon_switch_keyboard)
                val padding = dp(10)
                setPadding(padding, padding, padding, padding)
                layoutParams = FrameLayout.LayoutParams(dp(44), dp(44)).apply {
                    gravity = Gravity.BOTTOM or Gravity.END
                    val margin = dp(12)
                    bottomMargin = margin
                    rightMargin = margin
                }
                isClickable = true
                isFocusable = true
                isLongClickable = true
                visibility = View.GONE
            }.also(canvasFrame::addView)
        } else {
            null
        }

        // Numbers are entered at the editor's cursor, which only the keyboard has.
        var numberPadButton: TextView? = null
        var numberPad: NumberPad? = null
        if (hostMode == HostMode.IME) {
            numberPadButton = TextView(context).apply {
                text = context.getString(R.string.number_pad_label)
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(0xFFFFFFFF.toInt())
                background = ResourcesCompat.getDrawable(context.resources, R.drawable.button_background, null)
                contentDescription = context.getString(R.string.icon_number_pad)
                layoutParams = FrameLayout.LayoutParams(dp(44), dp(44)).apply {
                    gravity = Gravity.TOP or Gravity.START
                    val margin = dp(12)
                    // Below the locate button.
                    topMargin = margin + dp(52)
                    marginStart = margin
                }
                isClickable = true
                isFocusable = true
                visibility = View.GONE
            }.also(canvasFrame::addView)

            // Added last, so that it covers the canvas and the buttons on it.
            numberPad = NumberPad(context).apply {
                visibility = View.GONE
            }
            canvasFrame.addView(
                numberPad,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF000000.toInt())
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.updatePadding(top = insets.top, bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
        }

        var settingsIcon: ImageView? = null
        var keyboardBanner: TextView? = null
        if (hostMode == HostMode.APP) {
            val topBar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(0xFF000000.toInt())
                setPadding(dp(16), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            val titleView = TextView(context).apply {
                text = context.getString(R.string.app_name).lowercase()
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 22f
                typeface = ResourcesCompat.getFont(context, R.font.inter_semibold_italic)
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            settingsIcon = ImageView(context).apply {
                setImageResource(R.drawable.settings_24px)
                setColorFilter(0xFFFFFFFF.toInt())
                contentDescription = context.getString(R.string.icon_settings)
                val size = dp(48)
                val iconPadding = dp(12)
                setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
                layoutParams = LinearLayout.LayoutParams(size, size)
                isClickable = true
                isFocusable = true
                val outValue = TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
                setBackgroundResource(outValue.resourceId)
            }

            topBar.addView(titleView)
            topBar.addView(settingsIcon)
            root.addView(topBar)

            keyboardBanner = TextView(context).apply {
                text = context.getString(R.string.keyboard_banner)
                setTextColor(0xFF000000.toInt())
                setBackgroundColor(0xFFE3E3E3.toInt())
                textSize = 14f
                typeface = ResourcesCompat.getFont(context, R.font.inter_italic)
                setPadding(dp(16), dp(10), dp(16), dp(10))
                isClickable = true
                isFocusable = true
                visibility = View.GONE
            }
            root.addView(
                keyboardBanner,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        if (hostMode == HostMode.APP) {
            val outputFrame = FrameLayout(context)
            outputFrame.addView(
                outputView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            val copyIcon = ImageView(context).apply {
                setImageResource(R.drawable.content_copy_24px)
                setColorFilter(0xFF000000.toInt())
                val size = dp(24)
                val margin = dp(8)
                layoutParams = FrameLayout.LayoutParams(size, size).apply {
                    gravity = Gravity.BOTTOM or Gravity.END
                    rightMargin = margin
                    bottomMargin = margin
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = android.content.ClipData.newPlainText("Copied Text", outputView.text)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            }
            outputFrame.addView(copyIcon)

            root.addView(
                outputFrame,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(72)
                )
            )
        }

        val divider = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            )
            setBackgroundColor(0xFF000000.toInt())
        }
        root.addView(divider)

        root.addView(
            canvasFrame,
            if (hostMode.isCompact) {
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            } else {
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
        )

        return DasherHostViews(
            root = root,
            canvasView = canvasView,
            outputView = outputView,
            statusView = statusView,
            modeSwitch = modeSwitch,
            calibrateButton = calibrateButton,
            languageModelSpinner = languageModelSpinner,
            settingsButton = settingsIcon,
            canvasFrame = canvasFrame,
            canvasCalibrateButton = canvasCalibrateButton,
            locateButton = locateButton,
            dictationButton = dictationButton,
            lettersButton = lettersButton,
            switchKeyboardButton = switchKeyboardButton,
            numberPadButton = numberPadButton,
            numberPad = numberPad,
            keyboardBanner = keyboardBanner
        )
    }
}
