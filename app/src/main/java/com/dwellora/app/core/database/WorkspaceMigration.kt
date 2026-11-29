package com.dwellora.app.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2=object:Migration(1,2) {
    override fun migrate(db:SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS plan_documents (projectId TEXT NOT NULL PRIMARY KEY, revision INTEGER NOT NULL, payload TEXT NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        listOf("construction_tasks","budget_lines","site_photos","maintenance_items").forEach { table ->
            db.execSQL("CREATE TABLE IF NOT EXISTS $table (id TEXT NOT NULL PRIMARY KEY, projectId TEXT NOT NULL, payload TEXT NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_${table}_projectId ON $table(projectId)")
        }
        db.execSQL("CREATE TABLE IF NOT EXISTS site_snapshots (id TEXT NOT NULL PRIMARY KEY, projectId TEXT NOT NULL, title TEXT NOT NULL, recordedAt INTEGER NOT NULL, payload TEXT NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_site_snapshots_projectId ON site_snapshots(projectId)")
    }
}

val MIGRATION_2_3=object:Migration(2,3) {
    override fun migrate(db:SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS design_drafts (projectId TEXT NOT NULL PRIMARY KEY, baseRevision INTEGER NOT NULL, cursor INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE TABLE IF NOT EXISTS design_draft_steps (projectId TEXT NOT NULL, position INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(projectId, position), FOREIGN KEY(projectId) REFERENCES design_drafts(projectId) ON UPDATE NO ACTION ON DELETE CASCADE)")
    }
}

val MIGRATION_3_4=object:Migration(3,4) {
    override fun migrate(db:SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE projects ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'INR'")
        db.execSQL("CREATE TABLE IF NOT EXISTS ar_reference_images (projectId TEXT NOT NULL PRIMARY KEY, payload TEXT NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
    }
}
