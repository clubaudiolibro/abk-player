package voice.core.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// the stats show a book after its files are gone, and a backup carries it to a new phone
@Entity(tableName = "stats_book")
public class StatsBook(
  @PrimaryKey public val bookId: BookId,
  public val name: String,
  public val cover: ByteArray?,
  // the listening chart of a finished book needs it after the files are gone
  @ColumnInfo(defaultValue = "NULL") public val durationMillis: Long? = null,
)
