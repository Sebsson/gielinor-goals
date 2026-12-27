package com.gielinorgoals.tracking;

import java.util.List;
import java.util.function.Consumer;

/**
 * Uppslagningar som aldrig frågar spelet, för dialogtester i andra paket.
 */
public final class TestLookups
{
	private TestLookups()
	{
	}

	public static CompletionLookup completion()
	{
		return new CompletionLookup(null, null)
		{
			@Override
			public void load(Consumer<CompletionStatus> callback)
			{
				// Som innan klienttråden har svarat.
			}
		};
	}

	public static CollectionLogCatalog collectionLog()
	{
		return new CollectionLogCatalog(null, null)
		{
			@Override
			public void loadItems(Consumer<List<CollectionLogStructure.LogItem>> callback)
			{
				callback.accept(List.of());
			}
		};
	}
}
