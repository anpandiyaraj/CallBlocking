package com.example.callblocker.data;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class CallBlockerDao_Impl implements CallBlockerDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<BlockedContact> __insertionAdapterOfBlockedContact;

  private final EntityInsertionAdapter<AppSettings> __insertionAdapterOfAppSettings;

  private final EntityInsertionAdapter<BlockedCall> __insertionAdapterOfBlockedCall;

  private final EntityDeletionOrUpdateAdapter<BlockedContact> __deletionAdapterOfBlockedContact;

  private final SharedSQLiteStatement __preparedStmtOfDeleteByNameOrNumber;

  private final SharedSQLiteStatement __preparedStmtOfClearCallLogs;

  public CallBlockerDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfBlockedContact = new EntityInsertionAdapter<BlockedContact>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `blocked_contacts` (`id`,`name`,`phoneNumber`,`isPermanentlyBlocked`,`startBlockTime`,`endBlockTime`,`daysOfWeek`) VALUES (nullif(?, 0),?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final BlockedContact entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getName());
        statement.bindString(3, entity.getPhoneNumber());
        final int _tmp = entity.isPermanentlyBlocked() ? 1 : 0;
        statement.bindLong(4, _tmp);
        statement.bindString(5, entity.getStartBlockTime());
        statement.bindString(6, entity.getEndBlockTime());
        statement.bindString(7, entity.getDaysOfWeek());
      }
    };
    this.__insertionAdapterOfAppSettings = new EntityInsertionAdapter<AppSettings>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `app_settings` (`id`,`isBlockedPaused`) VALUES (?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final AppSettings entity) {
        statement.bindLong(1, entity.getId());
        final int _tmp = entity.isBlockedPaused() ? 1 : 0;
        statement.bindLong(2, _tmp);
      }
    };
    this.__insertionAdapterOfBlockedCall = new EntityInsertionAdapter<BlockedCall>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `blocked_calls` (`id`,`phoneNumber`,`name`,`timestamp`,`dayOfWeek`,`time`) VALUES (nullif(?, 0),?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final BlockedCall entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getPhoneNumber());
        statement.bindString(3, entity.getName());
        statement.bindLong(4, entity.getTimestamp());
        statement.bindLong(5, entity.getDayOfWeek());
        statement.bindString(6, entity.getTime());
      }
    };
    this.__deletionAdapterOfBlockedContact = new EntityDeletionOrUpdateAdapter<BlockedContact>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `blocked_contacts` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final BlockedContact entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__preparedStmtOfDeleteByNameOrNumber = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM blocked_contacts WHERE name = ? OR phoneNumber = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearCallLogs = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM blocked_calls";
        return _query;
      }
    };
  }

  @Override
  public Object insertBlockedContact(final BlockedContact contact,
      final Continuation<Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfBlockedContact.insertAndReturnId(contact);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertAppSettings(final AppSettings settings,
      final Continuation<Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfAppSettings.insertAndReturnId(settings);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertBlockedCall(final BlockedCall call, final Continuation<Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfBlockedCall.insertAndReturnId(call);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteBlockedContact(final BlockedContact contact,
      final Continuation<Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        int _total = 0;
        __db.beginTransaction();
        try {
          _total += __deletionAdapterOfBlockedContact.handle(contact);
          __db.setTransactionSuccessful();
          return _total;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteByNameOrNumber(final String name, final String phoneNumber,
      final Continuation<Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteByNameOrNumber.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, name);
        _argIndex = 2;
        _stmt.bindString(_argIndex, phoneNumber);
        try {
          __db.beginTransaction();
          try {
            final Integer _result = _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteByNameOrNumber.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearCallLogs(final Continuation<Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearCallLogs.acquire();
        try {
          __db.beginTransaction();
          try {
            final Integer _result = _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearCallLogs.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<BlockedContact>> getAllBlockedContacts() {
    final String _sql = "SELECT * FROM blocked_contacts ORDER BY name ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"blocked_contacts"}, new Callable<List<BlockedContact>>() {
      @Override
      @NonNull
      public List<BlockedContact> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfIsPermanentlyBlocked = CursorUtil.getColumnIndexOrThrow(_cursor, "isPermanentlyBlocked");
          final int _cursorIndexOfStartBlockTime = CursorUtil.getColumnIndexOrThrow(_cursor, "startBlockTime");
          final int _cursorIndexOfEndBlockTime = CursorUtil.getColumnIndexOrThrow(_cursor, "endBlockTime");
          final int _cursorIndexOfDaysOfWeek = CursorUtil.getColumnIndexOrThrow(_cursor, "daysOfWeek");
          final List<BlockedContact> _result = new ArrayList<BlockedContact>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final BlockedContact _item;
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpPhoneNumber;
            _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            final boolean _tmpIsPermanentlyBlocked;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsPermanentlyBlocked);
            _tmpIsPermanentlyBlocked = _tmp != 0;
            final String _tmpStartBlockTime;
            _tmpStartBlockTime = _cursor.getString(_cursorIndexOfStartBlockTime);
            final String _tmpEndBlockTime;
            _tmpEndBlockTime = _cursor.getString(_cursorIndexOfEndBlockTime);
            final String _tmpDaysOfWeek;
            _tmpDaysOfWeek = _cursor.getString(_cursorIndexOfDaysOfWeek);
            _item = new BlockedContact(_tmpId,_tmpName,_tmpPhoneNumber,_tmpIsPermanentlyBlocked,_tmpStartBlockTime,_tmpEndBlockTime,_tmpDaysOfWeek);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public List<BlockedContact> getAllBlockedContactsSync() {
    final String _sql = "SELECT * FROM blocked_contacts";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    __db.assertNotSuspendingTransaction();
    final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
    try {
      final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
      final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
      final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
      final int _cursorIndexOfIsPermanentlyBlocked = CursorUtil.getColumnIndexOrThrow(_cursor, "isPermanentlyBlocked");
      final int _cursorIndexOfStartBlockTime = CursorUtil.getColumnIndexOrThrow(_cursor, "startBlockTime");
      final int _cursorIndexOfEndBlockTime = CursorUtil.getColumnIndexOrThrow(_cursor, "endBlockTime");
      final int _cursorIndexOfDaysOfWeek = CursorUtil.getColumnIndexOrThrow(_cursor, "daysOfWeek");
      final List<BlockedContact> _result = new ArrayList<BlockedContact>(_cursor.getCount());
      while (_cursor.moveToNext()) {
        final BlockedContact _item;
        final int _tmpId;
        _tmpId = _cursor.getInt(_cursorIndexOfId);
        final String _tmpName;
        _tmpName = _cursor.getString(_cursorIndexOfName);
        final String _tmpPhoneNumber;
        _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
        final boolean _tmpIsPermanentlyBlocked;
        final int _tmp;
        _tmp = _cursor.getInt(_cursorIndexOfIsPermanentlyBlocked);
        _tmpIsPermanentlyBlocked = _tmp != 0;
        final String _tmpStartBlockTime;
        _tmpStartBlockTime = _cursor.getString(_cursorIndexOfStartBlockTime);
        final String _tmpEndBlockTime;
        _tmpEndBlockTime = _cursor.getString(_cursorIndexOfEndBlockTime);
        final String _tmpDaysOfWeek;
        _tmpDaysOfWeek = _cursor.getString(_cursorIndexOfDaysOfWeek);
        _item = new BlockedContact(_tmpId,_tmpName,_tmpPhoneNumber,_tmpIsPermanentlyBlocked,_tmpStartBlockTime,_tmpEndBlockTime,_tmpDaysOfWeek);
        _result.add(_item);
      }
      return _result;
    } finally {
      _cursor.close();
      _statement.release();
    }
  }

  @Override
  public Flow<AppSettings> getAppSettings() {
    final String _sql = "SELECT * FROM app_settings WHERE id = 0";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"app_settings"}, new Callable<AppSettings>() {
      @Override
      @Nullable
      public AppSettings call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfIsBlockedPaused = CursorUtil.getColumnIndexOrThrow(_cursor, "isBlockedPaused");
          final AppSettings _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final boolean _tmpIsBlockedPaused;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsBlockedPaused);
            _tmpIsBlockedPaused = _tmp != 0;
            _result = new AppSettings(_tmpId,_tmpIsBlockedPaused);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public AppSettings getAppSettingsSync() {
    final String _sql = "SELECT * FROM app_settings WHERE id = 0";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    __db.assertNotSuspendingTransaction();
    final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
    try {
      final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
      final int _cursorIndexOfIsBlockedPaused = CursorUtil.getColumnIndexOrThrow(_cursor, "isBlockedPaused");
      final AppSettings _result;
      if (_cursor.moveToFirst()) {
        final int _tmpId;
        _tmpId = _cursor.getInt(_cursorIndexOfId);
        final boolean _tmpIsBlockedPaused;
        final int _tmp;
        _tmp = _cursor.getInt(_cursorIndexOfIsBlockedPaused);
        _tmpIsBlockedPaused = _tmp != 0;
        _result = new AppSettings(_tmpId,_tmpIsBlockedPaused);
      } else {
        _result = null;
      }
      return _result;
    } finally {
      _cursor.close();
      _statement.release();
    }
  }

  @Override
  public Flow<List<BlockedCall>> getRecentBlockedCalls() {
    final String _sql = "SELECT * FROM blocked_calls ORDER BY timestamp DESC LIMIT 50";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"blocked_calls"}, new Callable<List<BlockedCall>>() {
      @Override
      @NonNull
      public List<BlockedCall> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfDayOfWeek = CursorUtil.getColumnIndexOrThrow(_cursor, "dayOfWeek");
          final int _cursorIndexOfTime = CursorUtil.getColumnIndexOrThrow(_cursor, "time");
          final List<BlockedCall> _result = new ArrayList<BlockedCall>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final BlockedCall _item;
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final String _tmpPhoneNumber;
            _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final int _tmpDayOfWeek;
            _tmpDayOfWeek = _cursor.getInt(_cursorIndexOfDayOfWeek);
            final String _tmpTime;
            _tmpTime = _cursor.getString(_cursorIndexOfTime);
            _item = new BlockedCall(_tmpId,_tmpPhoneNumber,_tmpName,_tmpTimestamp,_tmpDayOfWeek,_tmpTime);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
