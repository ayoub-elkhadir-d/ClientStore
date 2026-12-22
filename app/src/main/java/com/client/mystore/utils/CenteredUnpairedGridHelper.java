package com.client.mystore.utils;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Reusable 2-column GridLayoutManager helper that spans section headers across 2 columns
 * and horizontally centers any unpaired final document card within its date group
 * at exact 1-column card width.
 */
public final class CenteredUnpairedGridHelper {

    public interface GroupedGridAdapter {
        boolean isHeader(int position);
        boolean isUnpairedInGroup(int position);
    }

    private CenteredUnpairedGridHelper() {
    }

    public static void attach(@NonNull RecyclerView recyclerView,
                              @NonNull GridLayoutManager glm,
                              @NonNull GroupedGridAdapter adapter) {
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (adapter.isHeader(position) || adapter.isUnpairedInGroup(position)) {
                    return 2;
                }
                return 1;
            }
        });
        recyclerView.setLayoutManager(glm);
        recyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
                                       @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                int pos = parent.getChildAdapterPosition(view);
                if (pos == RecyclerView.NO_POSITION) return;
                ViewGroup.LayoutParams rawLp = view.getLayoutParams();
                if (!(rawLp instanceof ViewGroup.MarginLayoutParams)) return;
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) rawLp;

                if (adapter.isUnpairedInGroup(pos)) {
                    int parentWidth = parent.getWidth() > 0 ? parent.getWidth() : parent.getMeasuredWidth();
                    int availWidth = parentWidth - parent.getPaddingLeft() - parent.getPaddingRight();
                    if (availWidth > 0) {
                        int cardWidth = (availWidth / 2) - lp.leftMargin - lp.rightMargin;
                        if (lp.width != cardWidth) {
                            lp.width = cardWidth;
                            view.setLayoutParams(lp);
                        }
                        outRect.left = availWidth / 4;
                        outRect.right = availWidth / 4;
                    } else {
                        parent.post(parent::invalidateItemDecorations);
                    }
                } else if (!adapter.isHeader(pos) && lp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                    lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                    view.setLayoutParams(lp);
                }
            }
        });
    }
}
