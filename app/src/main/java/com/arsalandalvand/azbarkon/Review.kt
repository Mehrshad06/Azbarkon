package com.arsalandalvand.azbarkon

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "reviews",
    foreignKeys = [ForeignKey(entity = Beyt::class, parentColumns = ["id"],
        childColumns = ["beytId"], onDelete = ForeignKey.CASCADE)]
)
data class Review(
    @PrimaryKey val beytId: Int,
    val box: Int = 0,
    val due: Long = 0,
    val attempts: Int = 0,
    val correct: Int = 0,
    val meaning: String = ""
)

@Dao
abstract class ReviewDao {
    @Query("SELECT * FROM reviews")
    abstract fun observe(): Flow<List<Review>>

    @Query("SELECT * FROM reviews WHERE beytId = :id")
    abstract suspend fun find(id: Int): Review?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun save(review: Review)

    @Transaction
    open suspend fun grade(id: Int, success: Boolean, day: Long) {
        val old = find(id) ?: Review(id)
        if (old.due > day) return
        val step = advance(old.box, success, day)
        save(old.copy(box = step.box, due = step.due, attempts = old.attempts + 1,
            correct = old.correct + if (success) 1 else 0))
    }

    @Transaction
    open suspend fun annotate(id: Int, text: String) {
        save((find(id) ?: Review(id)).copy(meaning = text.trim()))
    }
}
