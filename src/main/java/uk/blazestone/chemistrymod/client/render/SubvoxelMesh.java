package uk.blazestone.chemistrymod.client.render;

import com.mojang.blaze3d.vertex.*;
import uk.blazestone.chemistrymod.subvoxel.SVONode;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SubvoxelMesh {
	private static final ExecutorService EXECUTOR_SERVICE = Executors.newFixedThreadPool(4);

	private VertexBuffer mVertexBuffer;
	private MeshData mUploadMeshData;
	private VerticalSubvoxelChunk mPendingChunk;
	private ByteBufferBuilder mUploadVertexBufferBuilder;
	private boolean mGeneratingMesh;
	private boolean mMeshDirty;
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
				int renderDepth = Math.min(1, depth);
				int cubes = 1 << (depth - renderDepth);
				float renderScale = 1.0f / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL;
				float scaledX = x * renderScale;
				float scaledY = y * renderScale;
				float scaledZ = z * renderScale;
				float scale = (1 << renderDepth) * renderScale;
				float colourScale = scale * 4.0f;
				float red = 230 / 255.0f * colourScale;
				float green = 240 / 255.0f * colourScale;
				float blue = 250 / 255.0f * colourScale;
				for (int cubeX = 0; cubeX < cubes; cubeX++) {
					for (int cubeY = 0; cubeY < cubes; cubeY++) {
						for (int cubeZ = 0; cubeZ < cubes; cubeZ++) {
							float startX = scaledX + cubeX * scale;
							float startY = scaledY + cubeY * scale;
							float startZ = scaledZ + cubeZ * scale;
							addCube(bufferBuilder, startX, startY, startZ, startX + scale, startY + scale, startZ + scale, (int) (red * 255.0), (int) (green * 255.0), (int) (blue * 255.0), 255);
						}
					}
				}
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
				synchronized (this) {
					if (mUploadMeshData != null) {
						mUploadMeshData.close();
						mUploadVertexBufferBuilder.close();
					}
					mUploadMeshData = meshData;
					mUploadVertexBufferBuilder = byteBufferBuilder;
					if (meshData == null) {
						mUploadVertexBufferBuilder.close();
						mUploadVertexBufferBuilder = null;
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

	public synchronized VertexBuffer getVertexBuffer() {
		if (mUploadMeshData != null) {
			mVertexBuffer.bind();
			mVertexBuffer.upload(mUploadMeshData);
			mUploadMeshData.close();
			mUploadMeshData = null;
			mUploadVertexBufferBuilder.close();
			mEmpty = false;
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
		}
	}
}
