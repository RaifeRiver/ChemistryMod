package uk.blazestone.chemistrymod.client.render;

import com.mojang.blaze3d.vertex.*;
import uk.blazestone.chemistrymod.subvoxel.SVONode;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

public class SubvoxelMesh {
	private VertexBuffer mVertexBuffer;
	private ByteBufferBuilder mIndexBuffer;
	private MeshData.SortState mSortState;
	private boolean mSorted;
	private double mLastSortX;
	private double mLastSortY;
	private double mLastSortZ;

	private void addCube(BufferBuilder bufferBuilder, float startX, float startY, float startZ, float endX, float endY, float endZ, int r, int g, int b, int a) {
		bufferBuilder.addVertex(startX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(startX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, endZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, startY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, startZ).setColor(r, g, b, a);
		bufferBuilder.addVertex(endX, endY, endZ).setColor(r, g, b, a);
	}

	private void generateNodeMesh(BufferBuilder bufferBuilder, int depth, int x, int y, int z, VerticalSubvoxelChunk subvoxelChunk, SVONode node) {
		if (node == null) {
			return;
		}
		if (!node.isLeafNode()) {
			if (node.getFirstChildIndex() != -1) {
				depth--;
				for (int i = 0; i < 8; i++) {
					generateNodeMesh(bufferBuilder, depth, x + ((i & 1) << depth), y + ((i & 2) >> 1 << depth), z + ((i & 4) >> 2 << depth), subvoxelChunk, subvoxelChunk.getChildNode(node, i));
				}
			}
		}
		else {
			if (node.getFirstChildIndex() == 1) {
				float renderScale = 1.0f / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL;
				float scaledX = x * renderScale;
				float scaledY = y * renderScale;
				float scaledZ = z * renderScale;
				addCube(bufferBuilder, scaledX, scaledY, scaledZ, scaledX + renderScale, scaledY + renderScale, scaledZ + renderScale, 254, 0, 254, 10);
			}
		}
	}

	public void generateMesh(VerticalSubvoxelChunk subvoxelChunk) {
		if (mVertexBuffer != null) {
			mVertexBuffer.close();
		}
		BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		generateNodeMesh(bufferBuilder, Integer.numberOfTrailingZeros(VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL * 16) + 1, 0, 0, 0, subvoxelChunk, subvoxelChunk.getRootNode());
		MeshData meshData = bufferBuilder.build();
		if (meshData == null) {
			return;
		}
		mIndexBuffer = new ByteBufferBuilder(meshData.drawState().indexCount() * 4);
		mSortState = meshData.sortQuads(mIndexBuffer, VertexSorting.byDistance(0.0f, 0.0f, 0.0f));
		mVertexBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
		mVertexBuffer.bind();
		mVertexBuffer.upload(meshData);
		VertexBuffer.unbind();
	}

	public void sortQuads(double x, double y, double z) {
		if (mVertexBuffer == null) {
			return;
		}
		if (mSorted && Math.abs(mLastSortX - x) < 0.1f && Math.abs(mLastSortY - y) < 0.1f && Math.abs(mLastSortZ - z) < 0.1f) {
			return;
		}
		ByteBufferBuilder.Result indexBuffer = mSortState.buildSortedIndexBuffer(mIndexBuffer, VertexSorting.byDistance((float) x, (float) y, (float) z));
		if (indexBuffer == null) {
			return;
		}
		mVertexBuffer.bind();
		mVertexBuffer.uploadIndexBuffer(indexBuffer);
		VertexBuffer.unbind();
		indexBuffer.close();
		mSorted = true;
		mLastSortX = x;
		mLastSortY = y;
		mLastSortZ = z;
	}

	public VertexBuffer getVertexBuffer() {
		return mVertexBuffer;
	}

	public void close() {
		if (mVertexBuffer != null) {
			mVertexBuffer.close();
			mVertexBuffer = null;
			mIndexBuffer.close();
			mIndexBuffer = null;
		}
	}
}
