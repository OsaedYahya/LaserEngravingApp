import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.RecyclerView

class GridSpacingItemDecoration(
    private val spanCount: Int,
    private val spacing: Int
) : RecyclerView.ItemDecoration() {

    override fun getItemOffsets(
        outRect: Rect, view: View,
        parent: RecyclerView, state: RecyclerView.State
    ) {
        val position = parent.getChildAdapterPosition(view) // item position
        val column = position % spanCount // item column

        // spacing - column * spacing / spanCount
        outRect.left = column * spacing / spanCount
        // (column + 1) * spacing / spanCount
        outRect.right = spacing - (column + 1) * spacing / spanCount

        // Only add top margin for items in rows after the first
        if (position >= spanCount) {
            outRect.top = spacing
        }
    }
}
