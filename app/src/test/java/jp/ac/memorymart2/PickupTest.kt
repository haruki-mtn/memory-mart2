package jp.ac.memorymart2

import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.PickupState
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PickupTest {
    private class FakeRepository(val checkPending: () -> Unit) : PickupRepository {
        var offline = true
        override suspend fun pick(id: String): Int {
            checkPending()
            if (offline) throw IOException()
            return 5
        }
        override suspend fun putBack(id: String) {
            checkPending()
            if (offline) throw IOException()
        }
    }

    @Test fun onlyConfirmedChangesAreVisible() = runBlocking {
        val state = PickupState(false, 3)
        fun checkState(selected: Boolean, count: Int) {
            assertEquals(selected, state.selected)
            assertEquals(count, state.count)
        }
        val take = FakeRepository { checkState(false, 3) }
        assertTrue(attempt { state.take(take, "id") }.exceptionOrNull() is IOException)
        checkState(false, 3)
        take.offline = false
        state.take(take, "id")
        checkState(true, 5)

        val back = FakeRepository { checkState(true, 5) }
        assertTrue(attempt { state.returnToShelf(back, "id") }.exceptionOrNull() is IOException)
        checkState(true, 5)
        back.offline = false
        state.returnToShelf(back, "id")
        checkState(false, 4)
    }

    @Test fun errorMessages() {
        assertEquals(R.string.own_pick, failure(Exception("CANNOT_PICK_OWN")))
        assertEquals(R.string.missing, failure(Exception("MEMORY_NOT_FOUND")))
        assertEquals(R.string.expired, failure(Exception("NOT_AUTHENTICATED")))
        assertEquals(R.string.network, failure(SocketTimeoutException()))
        assertEquals(R.string.network, failure(Exception(IOException())))
        assertEquals(R.string.server, failure(Exception("unknown")))
        assertEquals("[redacted]", safeDatabaseMessage("Bearer abc.xyz"))
        assertEquals("column … does not exist", safeDatabaseMessage("column \"private\" does not exist"))
    }
}
