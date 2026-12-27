package megamek.client.bot.princess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import megamek.common.board.Coords;
import megamek.common.moves.Key;
import megamek.common.moves.MovePath;
import megamek.common.rolls.TargetRoll;

class PathRankerStateTest {
	private PathRankerState pathRankerState;	
	MovePath fakePath;
	
	@BeforeEach
    void beforeEach() {
		// these values don't matter, we just need something in there 
		Coords fake = new Coords(0, 0);
		Coords fake2 = new Coords(0, 1);
		Key fakeKey = new Key(fake2, 0, 1);
		List<TargetRoll> fakeList = new ArrayList<>();
		fakePath = mock(MovePath.class);
		
		pathRankerState = new PathRankerState();
		pathRankerState.getIncomingFriendlyArtilleryDamage().put(fake, 1.1);
		pathRankerState.getPathSuccessProbabilities().put(fakeKey, 2.2);
		pathRankerState.putPSRList(fakePath, fakeList);
	}
	
	@Test
	void testSmallClear() {
		pathRankerState.clearPerRankPathsData();
		assertEquals(pathRankerState.getIncomingFriendlyArtilleryDamage().size(), 1);
		assertEquals(pathRankerState.getPathSuccessProbabilities().size(), 0);
		assertEquals(pathRankerState.getPSRList(fakePath), null);
	}
	
	@Test
	void testFullClear() {
		pathRankerState.clearState();
		assertEquals(pathRankerState.getIncomingFriendlyArtilleryDamage().size(), 0);
		assertEquals(pathRankerState.getPathSuccessProbabilities().size(), 0);
		assertEquals(pathRankerState.getPSRList(fakePath), null);
	}
}
