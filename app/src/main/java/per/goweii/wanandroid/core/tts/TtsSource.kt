package per.goweii.wanandroid.core.tts

data class TtsSource(
    val url: String,
    val cover: String?,
    val title: String?,
    val html: String,
    val fromReader: Boolean = false,
    val articleId: Int = -1,
    val collectId: Int = -1,
    val collected: Boolean = false,
) {
    override fun hashCode(): Int {
        return url.hashCode()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as TtsSource
        return url == other.url
    }
}
