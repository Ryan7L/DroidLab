package per.goweii.wanandroid.module.book.model

import android.os.Parcel
import android.os.Parcelable
import kotlinx.android.parcel.Parcelize
import per.goweii.rxhttp.request.base.BaseBean

@Parcelize
data class BookBean(
    val id: Int,
    val courseId: Int,
    val cover: String,
    val author: String,
    val name: String,
    val desc: String,
    val lisense: String,
    val lisenseLink: String,
    val order: Int,
    val parentChapterId: Int,
    val userControlSetTop: Boolean,
    val visible: Int,
): BaseBean(), Parcelable {
    constructor(parcel: Parcel) : this(
        parcel.readInt(),
        parcel.readInt(),
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readInt(),
        parcel.readInt(),
        parcel.readByte() != 0.toByte(),
        parcel.readInt()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeInt(id)
        parcel.writeInt(courseId)
        parcel.writeString(cover)
        parcel.writeString(author)
        parcel.writeString(name)
        parcel.writeString(desc)
        parcel.writeString(lisense)
        parcel.writeString(lisenseLink)
        parcel.writeInt(order)
        parcel.writeInt(parentChapterId)
        parcel.writeByte(if (userControlSetTop) 1 else 0)
        parcel.writeInt(visible)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<BookBean> {
        override fun createFromParcel(parcel: Parcel): BookBean {
            return BookBean(parcel)
        }

        override fun newArray(size: Int): Array<BookBean?> {
            return arrayOfNulls(size)
        }
    }
}
