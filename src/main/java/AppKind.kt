package vn.labansung

import android.text.InputType.*
import android.view.inputmethod.EditorInfo

/** Xếp ô đang gõ vào một nhóm lớn. Chỉ chữ cái của nhóm được dùng khi học, không lưu tên ứng dụng. */
object AppKind {
 private val chat=listOf("zalo","orca","messag","mms","whatsapp","telegram","viber","instagram","discord","linecorp","skype","facebook","tencent","signal","snapchat","tiktok","musically")
 private val writing=listOf("android.gm","mail","outlook","docs","office","word","notion","samsung.android.app.notes","keep","evernote","slack","teams","onenote")
 fun of(info:EditorInfo):String{
  val type=info.inputType and TYPE_MASK_VARIATION
  val app=info.packageName.orEmpty()
  return when{
   info.imeOptions and EditorInfo.IME_MASK_ACTION==EditorInfo.IME_ACTION_SEARCH || type==TYPE_TEXT_VARIATION_URI->"s"
   type==TYPE_TEXT_VARIATION_SHORT_MESSAGE || chat.any{it in app}->"c"
   type==TYPE_TEXT_VARIATION_EMAIL_SUBJECT || type==TYPE_TEXT_VARIATION_LONG_MESSAGE || writing.any{it in app}->"m"
   else->""
  }
 }
}
