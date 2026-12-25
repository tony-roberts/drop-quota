package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Map;
import org.junit.Test;

public class GroupStorageSessionTest
{
	private final GroupStorageSession session = new GroupStorageSession();

	private void open(Map<Integer, Integer> contents)
	{
		assertTrue(session.show(contents, true));
		assertNull(session.onTick(true));
	}

	@Test
	public void contentsShownWhileOpeningAreTheSavedOnes()
	{
		// An old copy can be sent just before the fresh one
		assertTrue(session.show(Map.of(207, 1), true));
		assertTrue(session.show(Map.of(207, 100), true));
		assertNull(session.onTick(true));
		assertFalse(session.show(Map.of(207, 50), true));
	}

	@Test
	public void changesCountOnceSaved()
	{
		open(Map.of(207, 100));
		assertFalse(session.show(Map.of(207, 128), true));
		assertNull(session.onTick(true));
		session.saving();
		assertEquals(Map.of(207, 128), session.onTick(true));
	}

	@Test
	public void savingCanFinishAfterClosing()
	{
		open(Map.of(207, 100));
		session.show(Map.of(), true);
		assertNull(session.onTick(false));
		assertNull(session.onTick(false));
		session.saving();
		assertEquals(Map.of(), session.onTick(false));
	}

	@Test
	public void closingWithoutSavingForgetsTheChanges()
	{
		open(Map.of(207, 100));
		session.show(Map.of(207, 128), true);
		for (int i = 0; i < 6; i++)
		{
			assertNull(session.onTick(false));
		}
		assertFalse(session.isActive());
		session.saving();
		assertNull(session.onTick(false));
	}

	@Test
	public void contentsAreIgnoredWhileItIsClosed()
	{
		assertFalse(session.show(Map.of(207, 100), false));
		assertFalse(session.isActive());
	}
}
