package uk.blazestone.chemistrymod.client.render;

import com.mojang.blaze3d.vertex.*;
import uk.blazestone.chemistrymod.subvoxel.SVONode;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SubvoxelMesh {
	private static final ExecutorService EXECUTOR_SERVICE = Executors.newFixedThreadPool(4);

	private VertexBuffer mVertexBuffer;
	private MeshData.SortState mSortState;
	private ByteBufferBuilder.Result mUploadIndexBuffer;
	private MeshData mUploadMeshData;
	private VerticalSubvoxelChunk mPendingChunk;
	private ByteBufferBuilder mUploadVertexBufferBuilder;
	private ByteBufferBuilder mUploadIndexBufferBuilder;
	private boolean mSorted;
	private double mLastSortX;
	private double mLastSortY;
	private double mLastSortZ;
	private int mIndexBufferSize;
	private boolean mGeneratingMesh;
	private boolean mMeshDirty;
	private boolean mSortingMesh;
	private boolean mSortDirty;
	private boolean mEmpty;

	public SubvoxelMesh() {
		mVertexBuffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
		mEmpty = true;
	}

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
				addCube(bufferBuilder, scaledX, scaledY, scaledZ, scaledX + renderScale, scaledY + renderScale, scaledZ + renderScale, 0, 70, 200, 10);
			}
		}
	}

	public synchronized void generateMesh(VerticalSubvoxelChunk subvoxelChunk) {
		if (mGeneratingMesh) {
			mMeshDirty = true;
			mPendingChunk = subvoxelChunk;
			return;
		}
		mGeneratingMesh = true;
		mMeshDirty = false;
		EXECUTOR_SERVICE.submit(() -> {
			try {
				ByteBufferBuilder byteBufferBuilder = new ByteBufferBuilder(262144);
				BufferBuilder bufferBuilder = new BufferBuilder(byteBufferBuilder, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
				generateNodeMesh(bufferBuilder, Integer.numberOfTrailingZeros(VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL * 16), 0, 0, 0, subvoxelChunk, subvoxelChunk.getRootNode());
				MeshData meshData = bufferBuilder.build();
				MeshData.SortState sortState = null;
				int indexBufferSize = 0;
				ByteBufferBuilder indexBufferBuilder = null;
				if (meshData != null) {
					indexBufferSize = meshData.drawState().indexCount() * 4;
					indexBufferBuilder = new ByteBufferBuilder(indexBufferSize);
					sortState = meshData.sortQuads(indexBufferBuilder, VertexSorting.byDistance(0.0f, 0.0f, 0.0f));
				}
				synchronized (this) {
					if (mUploadMeshData != null) {
						mUploadMeshData.close();
					}
					mUploadMeshData = meshData;
					mSortState = sortState;
					mIndexBufferSize = indexBufferSize;
					mUploadVertexBufferBuilder = byteBufferBuilder;
					mUploadIndexBufferBuilder = indexBufferBuilder;
					if (meshData == null) {
						mEmpty = true;
					}
				}
			}
			catch (Throwable t) {
				t.printStackTrace();
			}
			finally {
				VerticalSubvoxelChunk remeshChunk = null;
				synchronized (this) {
					mGeneratingMesh = false;
					if (mMeshDirty) {
						remeshChunk = mPendingChunk;
						mMeshDirty = false;
					}
				}
				if (remeshChunk != null) {
					generateMesh(remeshChunk);
				}
			}
		});
	}

	private void sortQuads() {
		EXECUTOR_SERVICE.submit(() -> {
			try {
				ByteBufferBuilder indexBufferBuilder = new ByteBufferBuilder(mIndexBufferSize);
				ByteBufferBuilder.Result indexBuffer = mSortState.buildSortedIndexBuffer(indexBufferBuilder, VertexSorting.byDistance((float) mLastSortX, (float) mLastSortY, (float) mLastSortZ));
				if (indexBuffer == null) {
					return;
				}
				synchronized (this) {
					mUploadIndexBuffer = indexBuffer;
					mUploadIndexBufferBuilder = indexBufferBuilder;
				}
			}
			catch (Throwable t) {
				t.printStackTrace();
			}
			finally {
				boolean resort = false;
				synchronized (this) {
					mSortingMesh = false;
					if (mSortDirty) {
						resort = true;
						mSortDirty = false;
					}
				}
				if (resort) {
					sortQuads();
				}
			}
		});
	}

	public synchronized void sortQuads(double x, double y, double z) {
		if (mVertexBuffer == null) {
			return;
		}
		if (mSorted && Math.abs(mLastSortX - x) < 0.5f && Math.abs(mLastSortY - y) < 0.5f && Math.abs(mLastSortZ - z) < 0.5f) {
			return;
		}
		mSorted = true;
		if (mSortingMesh) {
			mSortDirty = true;
			return;
		}
		mSortingMesh = true;
		mSortDirty = false;
		mLastSortX = x;
		mLastSortY = y;
		mLastSortZ = z;
		sortQuads();
	}

	public synchronized VertexBuffer getVertexBuffer() {
		boolean bindBuffer = mUploadMeshData != null || mUploadIndexBuffer != null;
		if (bindBuffer) {
			mVertexBuffer.bind();
		}
		if (mUploadMeshData != null) {
			mVertexBuffer.upload(mUploadMeshData);
			mUploadMeshData.close();
			mUploadMeshData = null;
			mUploadVertexBufferBuilder.close();
			mEmpty = false;
		}
		if (mUploadIndexBuffer != null) {
			mVertexBuffer.uploadIndexBuffer(mUploadIndexBuffer);
			mUploadIndexBuffer.close();
			mUploadIndexBuffer = null;
		}
		if (bindBuffer) {
			if (mUploadIndexBufferBuilder != null) {
				mUploadIndexBufferBuilder.close();
				mUploadIndexBufferBuilder = null;
			}
			VertexBuffer.unbind();
		}
		if (mEmpty) {
			return null;
		}
		return mVertexBuffer;
	}

	public synchronized void close() {
		if (mVertexBuffer != null) {
			mVertexBuffer.close();
			mVertexBuffer = null;
			mSortState = null;
		}
	}
}
