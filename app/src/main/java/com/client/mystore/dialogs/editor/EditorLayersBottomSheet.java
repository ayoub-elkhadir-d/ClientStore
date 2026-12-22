package com.client.mystore.dialogs.editor;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.client.mystore.R;
import com.client.mystore.controllers.editor.EditorSelectionController;
import com.client.mystore.models.editor.DynamicInvoiceElement;
import com.client.mystore.models.editor.InvoiceElement;
import com.client.mystore.models.editor.InvoicePage;
import com.client.mystore.models.editor.TableElement;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * CapCut-style Layers Panel with z-order reordering, visibility, lock, rename, duplicate,
 * and critical financial element protection.
 */
public final class EditorLayersBottomSheet {

    private EditorLayersBottomSheet() {
    }

    public static boolean isCriticalFinancialElement(InvoiceElement el) {
        if (el instanceof TableElement) return true;
        if (el instanceof DynamicInvoiceElement) {
            String k = ((DynamicInvoiceElement) el).getFieldKey();
            return "invoice.number".equals(k)
                    || "totals.ht".equals(k)
                    || "totals.tva_summary".equals(k)
                    || "totals.ttc".equals(k);
        }
        return false;
    }

    public static void show(Context context, InvoicePage page,
                            EditorSelectionController selection, Runnable onMutated) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_editor_layers, null);
        dialog.setContentView(root);

        RecyclerView rv = root.findViewById(R.id.rv_editor_layers);
        rv.setLayoutManager(new LinearLayoutManager(context));

        List<InvoiceElement> layers = new ArrayList<>();
        Runnable refreshList = () -> {
            layers.clear();
            List<InvoiceElement> sorted = page.getElementsSortedByZ();
            Collections.reverse(sorted); // Topmost layer first
            layers.addAll(sorted);
        };
        refreshList.run();

        RecyclerView.Adapter<LayerVH> adapter = new RecyclerView.Adapter<LayerVH>() {
            @NonNull
            @Override
            public LayerVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_editor_layer, parent, false);
                return new LayerVH(v);
            }

            @Override
            public void onBindViewHolder(@NonNull LayerVH h, int pos) {
                InvoiceElement el = layers.get(pos);
                boolean isSelected = el.getId().equals(selection.getSelectedElementId());
                h.itemView.setBackgroundResource(isSelected
                        ? R.drawable.bg_drawer_item_active : R.drawable.bg_input_rounded_white);

                h.tvName.setText(el.getLabel());
                String typeLabel = el instanceof TableElement ? "جدول"
                        : (el instanceof DynamicInvoiceElement ? "حقل ديناميكي" : el.getType());
                h.tvType.setText(isCriticalFinancialElement(el) ? typeLabel + " • محمي" : typeLabel);

                h.btnVis.setAlpha(el.isVisible() ? 1.0f : 0.35f);
                h.btnLock.setAlpha(el.isLocked() ? 1.0f : 0.35f);

                h.itemView.setOnClickListener(v -> {
                    selection.select(page, el);
                    notifyDataSetChanged();
                    onMutated.run();
                });

                h.btnUp.setOnClickListener(v -> {
                    selection.bringForward(page, el);
                    refreshList.run();
                    notifyDataSetChanged();
                    onMutated.run();
                });

                h.btnDown.setOnClickListener(v -> {
                    selection.sendBackward(page, el);
                    refreshList.run();
                    notifyDataSetChanged();
                    onMutated.run();
                });

                h.btnVis.setOnClickListener(v -> {
                    if (el.isVisible() && isCriticalFinancialElement(el)) {
                        new MaterialAlertDialogBuilder(context)
                                .setTitle("تحذير")
                                .setMessage("هذا العنصر أساسي في الفاتورة الضريبية. هل تريد إخفاءه فعلاً؟")
                                .setPositiveButton("إخفاء", (d, w) -> {
                                    el.setVisible(false);
                                    if (el.getId().equals(selection.getSelectedElementId())) {
                                        selection.clearSelection();
                                    }
                                    notifyDataSetChanged();
                                    onMutated.run();
                                })
                                .setNegativeButton("إلغاء", null)
                                .show();
                    } else {
                        el.setVisible(!el.isVisible());
                        notifyDataSetChanged();
                        onMutated.run();
                    }
                });

                h.btnLock.setOnClickListener(v -> {
                    el.setLocked(!el.isLocked());
                    notifyDataSetChanged();
                    onMutated.run();
                });

                h.btnMore.setOnClickListener(v -> {
                    PopupMenu menu = new PopupMenu(context, v);
                    menu.getMenu().add(0, 1, 0, "إعادة التسمية");
                    menu.getMenu().add(0, 2, 1, "تكرار");
                    menu.getMenu().add(0, 3, 2, "حذف");
                    menu.setOnMenuItemClickListener(mi -> {
                        int id = mi.getItemId();
                        if (id == 1) {
                            EditText et = new EditText(context);
                            et.setText(el.getLabel());
                            new MaterialAlertDialogBuilder(context)
                                    .setTitle("إعادة تسمية الطبقة")
                                    .setView(et)
                                    .setPositiveButton("حفظ", (d, w) -> {
                                        String lbl = et.getText().toString().trim();
                                        if (!lbl.isEmpty()) {
                                            el.setLabel(lbl);
                                            notifyDataSetChanged();
                                            onMutated.run();
                                        }
                                    })
                                    .setNegativeButton("إلغاء", null)
                                    .show();
                        } else if (id == 2) {
                            selection.duplicateElement(page, el);
                            refreshList.run();
                            notifyDataSetChanged();
                            onMutated.run();
                        } else if (id == 3) {
                            if (isCriticalFinancialElement(el)) {
                                Toast.makeText(context, "لا يمكن حذف عنصر مالي أساسي من الفاتورة", Toast.LENGTH_SHORT).show();
                            } else {
                                selection.deleteElement(page, el);
                                refreshList.run();
                                notifyDataSetChanged();
                                onMutated.run();
                            }
                        }
                        return true;
                    });
                    menu.show();
                });
            }

            @Override
            public int getItemCount() {
                return layers.size();
            }
        };

        rv.setAdapter(adapter);
        dialog.show();
    }

    private static class LayerVH extends RecyclerView.ViewHolder {
        final TextView tvName, tvType, btnUp, btnDown;
        final ImageButton btnVis, btnLock, btnMore;

        LayerVH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_layer_name);
            tvType = itemView.findViewById(R.id.tv_layer_type);
            btnUp = itemView.findViewById(R.id.btn_layer_up);
            btnDown = itemView.findViewById(R.id.btn_layer_down);
            btnVis = itemView.findViewById(R.id.btn_layer_vis);
            btnLock = itemView.findViewById(R.id.btn_layer_lock);
            btnMore = itemView.findViewById(R.id.btn_layer_more);
        }
    }
}
