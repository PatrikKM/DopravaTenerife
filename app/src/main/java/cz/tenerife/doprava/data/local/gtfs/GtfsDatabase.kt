package cz.tenerife.doprava.data.local.gtfs

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GtfsStopEntity::class,
        GtfsRouteEntity::class,
        GtfsTripEntity::class,
        GtfsStopTimeEntity::class,
        GtfsCalendarEntity::class,
        GtfsCalendarDateEntity::class,
        GtfsMetadataEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GtfsDatabase : RoomDatabase() {

    abstract fun gtfsDao(): GtfsDao

    abstract fun routePlannerDao(): RoutePlannerDao

    companion object {
        private const val DB_NAME = "titsa_gtfs.db"

        fun create(context: Context): GtfsDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                GtfsDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
