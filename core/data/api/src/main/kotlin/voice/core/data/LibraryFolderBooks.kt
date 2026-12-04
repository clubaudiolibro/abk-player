package voice.core.data

import voice.core.documentfile.CachedDocumentFile

/**
 * The books directly in this folder of a library: each sub folder and each file is a book, unless
 * the folder only holds the numbered parts of one book, like "Betty-Part01.mp3" to
 * "Betty-Part10.mp3". Then the folder itself is that book.
 */
public fun CachedDocumentFile.booksInLibraryFolder(): List<CachedDocumentFile> {
  return if (holdsOneBookInParts()) listOf(this) else children
}

// Parts are numbered after a shared name ("Betty-Part01", "Titolo_parte2", "Capitolo 3 - ...") or
// just numbered ("01 - Prologo"). Files that look like whole books, like "Dune.m4b", are left as
// books of their own, so a library can still keep its single file books loose.
internal fun CachedDocumentFile.holdsOneBookInParts(): Boolean {
  if (children.any { it.isDirectory && it.audioFileCount() > 0 }) return false
  val files = children.filter { it.isAudioFile() }
  if (files.size < 2 || files.any { it.looksLikeWholeBook() }) return false
  val namesBeforeNumber = files.map { file ->
    val name = file.name.orEmpty().substringBeforeLast('.')
    val number = name.indexOfFirst { it.isDigit() }
    if (number == -1) return false
    name.substring(0, number).trim().lowercase()
  }
  return namesBeforeNumber.distinct().size == 1
}

public fun CachedDocumentFile.looksLikeWholeBook(): Boolean {
  return name.orEmpty().endsWith(".m4b", ignoreCase = true) || length > WHOLE_BOOK_MIN_BYTES
}

private const val WHOLE_BOOK_MIN_BYTES = 200_000_000L
