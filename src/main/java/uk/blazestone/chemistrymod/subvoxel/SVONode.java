package uk.blazestone.chemistrymod.subvoxel;

public class SVONode {
	private boolean mActive;
	private boolean mLeafNode;
	private int mFirstChildIndex;
	private SVONode mParentNode;
	private int mIndex;

	public void unpack(long packed) {
		mActive = (packed & 1) == 1;
		mLeafNode = (packed >> 1 & 1) == 1;
		mFirstChildIndex = (int) (packed >> 2);
		if (mFirstChildIndex == -1) {
			mLeafNode = true;
			mFirstChildIndex = 0;
		}
	}

	public void setActive(boolean active) {
		mActive = active;
	}

	public boolean isActive() {
		return mActive;
	}

	public void setLeafNode(boolean leafNode) {
		mLeafNode = leafNode;
	}

	public boolean isLeafNode() {
		return mLeafNode;
	}

	public void setFirstChildIndex(int firstChildIndex) {
		mFirstChildIndex = firstChildIndex;
	}

	public int getFirstChildIndex() {
		return mFirstChildIndex;
	}

	public void setParentNode(SVONode parentNode) {
		mParentNode = parentNode;
	}

	public SVONode getParentNode() {
		return mParentNode;
	}

	public void setIndex(int index) {
		mIndex = index;
	}

	public int getIndex() {
		return mIndex;
	}

	public int getChildIndex(int x, int y, int z) {
		return mFirstChildIndex + (x | y << 1 | z << 2);
	}

	public long pack() {
		long packed = 0;
		packed |= mActive ? 1 : 0;
		packed |= mLeafNode ? 2 : 0;
		packed |= (long) mFirstChildIndex << 2L;
		return packed;
	}

	public boolean contentsEqual(SVONode node) {
		if (mLeafNode != node.mLeafNode) {
			return false;
		}
		return mFirstChildIndex == node.mFirstChildIndex;
	}
}
