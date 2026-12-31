package app.linksheet.feature.shizuku

import android.os.Parcel
import android.os.Parcelable
import androidx.annotation.Keep

@Keep
data class ShizukuCommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) : Parcelable {
    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeInt(exitCode)
        parcel.writeString(stdout)
        parcel.writeString(stderr)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<ShizukuCommandResult> {
        override fun createFromParcel(parcel: Parcel): ShizukuCommandResult {
            return ShizukuCommandResult(
                exitCode = parcel.readInt(),
                stdout = parcel.readString() ?: "",
                stderr = parcel.readString() ?: "",
            )
        }

        override fun newArray(size: Int): Array<ShizukuCommandResult?> = arrayOfNulls(size)
    }
}
