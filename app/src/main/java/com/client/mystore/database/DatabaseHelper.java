package com.client.mystore.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.client.mystore.models.BackupRecord;
import com.client.mystore.models.Category;
import com.client.mystore.models.CreditRecord;
import com.client.mystore.models.DeletedProduct;
import com.client.mystore.models.Invoice;
import com.client.mystore.models.PaperConfig;
import com.client.mystore.models.Product;
import com.client.mystore.models.ProductImage;
import com.client.mystore.models.StockMovement;
import com.client.mystore.utils.editor.FactureDefaultTemplateFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * SQLite Database Helper for managing Categories, Products, Product Images,
 * Backup History, Deleted Products, Change Log, Credits, and Invoices.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "mystore.db";
    private static final int DATABASE_VERSION = 21;

    public static final String TABLE_POSTER_BACKGROUNDS = "poster_backgrounds";
    public static final String TABLE_SAVED_POSTERS = "saved_posters";

    public static int getDatabaseVersion() {
        return DATABASE_VERSION;
    }

    // Tax Invoice Tables (v9) & Customer Payments (v18)
    public static final String TABLE_TAX_CUSTOMERS = "tax_customers";
    public static final String TABLE_TAX_INVOICES = "tax_invoices";
    public static final String TABLE_TAX_INVOICE_ITEMS = "tax_invoice_items";
    public static final String TABLE_CUSTOMER_PAYMENTS = "customer_payments";

    // Extended Product Columns (v7 Stitch Upgrade)
    public static final String COL_PROD_BARCODE = "barcode";
    public static final String COL_PROD_SKU = "sku";
    public static final String COL_PROD_BRAND = "brand";
    public static final String COL_PROD_UNIT = "unit";
    public static final String COL_PROD_STOCK_QTY = "stock_quantity";
    public static final String COL_PROD_MIN_STOCK_ALERT = "min_stock_alert";
    public static final String COL_PROD_SUPPLIER_ID = "supplier_id";
    public static final String COL_PROD_WHOLESALE_PRICE = "wholesale_price";
    public static final String COL_PROD_INSTALLMENT_PRICE = "installment_price";
    public static final String COL_PROD_MIN_SELL_PRICE = "min_sell_price";
    public static final String COL_PROD_TVA_RATE = "tva_rate";
    public static final String COL_PROD_DEFAULT_DISCOUNT = "default_discount";
    public static final String COL_PROD_STORAGE_LOCATION = "storage_location";
    public static final String COL_PROD_EXPIRY_DATE = "expiry_date";
    public static final String COL_PROD_LOT_NUMBER = "lot_number";
    public static final String COL_PROD_ORIGIN_COUNTRY = "origin_country";
    public static final String COL_PROD_MATERIAL = "material";
    public static final String COL_PROD_AVAILABLE_IN_POS = "available_in_pos";
    public static final String COL_PROD_RETURNABLE = "returnable";
    public static final String COL_PROD_EXPIRY_ALERT_ENABLED = "expiry_alert_enabled";

    // Table: Suppliers (v7)
    public static final String TABLE_SUPPLIERS = "suppliers";
    public static final String COL_SUP_ID = "id";
    public static final String COL_SUP_NAME = "full_name";
    public static final String COL_SUP_PHONE = "phone";
    public static final String COL_SUP_COMPANY = "company_name";
    public static final String COL_SUP_ADDRESS = "address";
    public static final String COL_SUP_EXTRA_CONTACT = "extra_contact";
    public static final String COL_SUP_PAYMENT_TERM = "payment_term";
    public static final String COL_SUP_PAYMENT_MODE = "payment_mode";
    public static final String COL_SUP_IS_ACTIVE = "is_active";
    public static final String COL_SUP_NOTES = "notes";
    public static final String COL_SUP_CREATED_AT = "created_at";

    // Table: Supplier Product Purchases / Stock Batches (v12)
    public static final String TABLE_SUPPLIER_PURCHASES = "supplier_product_purchases";
    public static final String COL_SP_ID = "id";
    public static final String COL_SP_SUPPLIER_ID = "supplier_id";
    public static final String COL_SP_PRODUCT_ID = "product_id";
    public static final String COL_SP_SUPPLIED_QTY = "supplied_qty";
    public static final String COL_SP_REMAINING_QTY = "remaining_qty";
    public static final String COL_SP_SOLD_QTY = "sold_qty";
    public static final String COL_SP_UNIT_COST = "unit_cost";
    public static final String COL_SP_TOTAL_COST = "total_cost";
    public static final String COL_SP_PAYMENT_MODE_SNAP = "payment_mode_snapshot";
    public static final String COL_SP_PAYMENT_TERM_SNAP = "payment_term_snapshot";
    public static final String COL_SP_AMOUNT_PAID = "amount_paid";
    public static final String COL_SP_PAYABLE_GENERATED = "payable_generated";
    public static final String COL_SP_PAYMENT_STATUS = "payment_status";
    public static final String COL_SP_PURCHASE_DATE = "purchase_date";
    public static final String COL_SP_PURCHASE_MILLIS = "purchase_millis";
    public static final String COL_SP_NOTE = "note";
    public static final String COL_SP_CREATED_AT = "created_at";

    // Table: Stock Sale Allocations — FIFO batch tracing & return reversal (v12/v13)
    public static final String TABLE_STOCK_SALE_ALLOCATIONS = "stock_sale_allocations";
    public static final String SOURCE_SALES_INVOICE = "SALES_INVOICE";
    public static final String SOURCE_TAX_INVOICE = "TAX_INVOICE";
    public static final String COL_SSA_ID = "id";
    public static final String COL_SSA_SOURCE_TYPE = "source_type";
    public static final String COL_SSA_INVOICE_ID = "sales_invoice_id";
    public static final String COL_SSA_ITEM_ID = "sales_invoice_item_id";
    public static final String COL_SSA_PRODUCT_ID = "product_id";
    public static final String COL_SSA_PURCHASE_ID = "purchase_id";
    public static final String COL_SSA_SUPPLIER_ID = "supplier_id";
    public static final String COL_SSA_QTY_ALLOCATED = "qty_allocated";
    public static final String COL_SSA_QTY_RETURNED = "qty_returned";
    public static final String COL_SSA_UNIT_COST_SNAP = "unit_cost_snapshot";
    public static final String COL_SSA_PAYABLE_DELTA = "payable_delta";
    public static final String COL_SSA_CREATED_AT = "created_at";

    // Table: Supplier Payment Allocations — Links payments to settled batches (v12)
    public static final String TABLE_SUPPLIER_PAYMENT_ALLOCATIONS = "supplier_payment_allocations";
    public static final String COL_SPA_ID = "id";
    public static final String COL_SPA_TRANSACTION_ID = "transaction_id";
    public static final String COL_SPA_SUPPLIER_ID = "supplier_id";
    public static final String COL_SPA_PURCHASE_ID = "purchase_id";
    public static final String COL_SPA_ALLOCATED_AMOUNT = "allocated_amount";
    public static final String COL_SPA_CREATED_AT = "created_at";

    // Table: Product-Supplier Many-to-Many Relationship (v15)
    public static final String TABLE_PRODUCT_SUPPLIERS = "product_suppliers";
    public static final String COL_PS_ID = "id";
    public static final String COL_PS_PRODUCT_ID = "product_id";
    public static final String COL_PS_SUPPLIER_ID = "supplier_id";
    public static final String COL_PS_IS_ACTIVE = "is_active";
    public static final String COL_PS_CREATED_AT = "created_at";

    // Table: Supplier Transactions (v7)
    public static final String TABLE_SUPPLIER_TRANSACTIONS = "supplier_transactions";
    public static final String COL_ST_ID = "id";
    public static final String COL_ST_SUPPLIER_ID = "supplier_id";
    public static final String COL_ST_TYPE = "type";
    public static final String COL_ST_AMOUNT = "amount";
    public static final String COL_ST_PAYMENT_METHOD = "payment_method";
    public static final String COL_ST_DATE = "transaction_date";
    public static final String COL_ST_MILLIS = "transaction_millis";
    public static final String COL_ST_NOTE = "note";
    public static final String COL_ST_RECEIPT_PATH = "receipt_image_path";
    public static final String COL_ST_RUNNING_BALANCE = "running_balance";
    public static final String COL_ST_CREATED_AT = "created_at";

    // Table: Stock Movements (v7)
    public static final String TABLE_STOCK_MOVEMENTS = "stock_movements";
    public static final String COL_SM_ID = "id";
    public static final String COL_SM_PRODUCT_ID = "product_id";
    public static final String COL_SM_DELTA_QTY = "delta_qty";
    public static final String COL_SM_REASON = "reason";
    public static final String COL_SM_REFERENCE_ID = "reference_id";
    public static final String COL_SM_NOTE = "note";
    public static final String COL_SM_CREATED_AT = "created_at";

    // Table: Sales Invoices (v7 — Distinct from photo-based purchase receipts in TABLE_INVOICES)
    public static final String TABLE_SALES_INVOICES = "sales_invoices";
    public static final String COL_SI_ID = "id";
    public static final String COL_SI_NUMBER = "invoice_number";
    public static final String COL_SI_CUSTOMER_NAME = "customer_name";
    public static final String COL_SI_CUSTOMER_PHONE = "customer_phone";
    public static final String COL_SI_CUSTOMER_CODE = "customer_code";
    public static final String COL_SI_CUSTOMER_ICE = "customer_ice";
    public static final String COL_SI_CUSTOMER_ADDRESS = "customer_address";
    public static final String COL_SI_CUSTOMER_ID = "customer_id";
    public static final String COL_SI_LINKED_TAX_INVOICE_ID = "linked_tax_invoice_id";
    public static final String COL_SI_REMAINING_AMOUNT = "remaining_amount";
    public static final String COL_SI_STATUS = "status";
    public static final String COL_SI_PAYMENT_METHOD = "payment_method";
    public static final String COL_SI_PRICING_MODE = "pricing_mode";
    public static final String COL_SI_SUBTOTAL_ORIGINAL = "subtotal_original";
    public static final String COL_SI_DISCOUNT_TYPE = "discount_type";
    public static final String COL_SI_DISCOUNT_VALUE = "discount_value";
    public static final String COL_SI_DISCOUNT_AMOUNT = "discount_amount";
    public static final String COL_SI_DISCOUNT_SCOPE = "discount_scope";
    public static final String COL_SI_TAX_RATE = "tax_rate";
    public static final String COL_SI_TAX_AMOUNT = "tax_amount";
    public static final String COL_SI_TOTAL_NET = "total_net";
    public static final String COL_SI_AMOUNT_PAID = "amount_paid";
    public static final String COL_SI_CREATED_AT_MILLIS = "created_at_millis";
    public static final String COL_SI_CREATED_AT_LABEL = "created_at_label";
    public static final String COL_SI_NOTES = "notes";
    public static final String COL_SI_DOC_TYPE = "doc_type";
    public static final String COL_SI_DELIVERY_DATE = "delivery_date";
    public static final String COL_SI_RELATED_INVOICE_REF = "related_invoice_ref";
    public static final String COL_SI_DELIVERY_LOCATION = "delivery_location";
    public static final String COL_SI_RECEIVER_NAME = "receiver_name";
    public static final String COL_SI_RECEIVER_CONFIRMED = "receiver_confirmed";

    // Table: Sales Invoice Items (v7)
    public static final String TABLE_SALES_INVOICE_ITEMS = "sales_invoice_items";
    public static final String COL_SII_ID = "id";
    public static final String COL_SII_INVOICE_ID = "sales_invoice_id";
    public static final String COL_SII_PRODUCT_ID = "product_id";
    public static final String COL_SII_PRODUCT_NAME = "product_name_snapshot";
    public static final String COL_SII_UNIT_PRICE_STD = "unit_price_standard";
    public static final String COL_SII_UNIT_PRICE_APP = "unit_price_applied";
    public static final String COL_SII_UNIT_COST = "unit_cost_snapshot";
    public static final String COL_SII_QTY = "quantity";
    public static final String COL_SII_LINE_TOTAL = "line_total";
    public static final String COL_SII_DISCOUNT_ELIGIBLE = "discount_eligible";
    public static final String COL_SII_REQUESTED_QTY = "requested_qty";

    // Table: Invoice Templates (v7 — Moroccan A4 FACTURE designer)
    public static final String TABLE_INVOICE_TEMPLATES = "invoice_templates";
    public static final String COL_TPL_ID = "id";
    public static final String COL_TPL_NAME = "name";
    public static final String COL_TPL_IS_DEFAULT = "is_default";
    public static final String COL_TPL_PAPER_SIZE = "paper_size";
    public static final String COL_TPL_THEME_PRESET = "theme_preset";
    public static final String COL_TPL_SHOW_LOGO = "show_logo";
    public static final String COL_TPL_SHOW_STAMP = "show_stamp";
    public static final String COL_TPL_STAMP_PATH = "stamp_image_path";
    public static final String COL_TPL_STAMP_ROTATION = "stamp_rotation";
    public static final String COL_TPL_SHOW_COL_TVA = "show_col_tva";
    public static final String COL_TPL_SHOW_COL_REF = "show_col_ref";
    public static final String COL_TPL_SHOW_COL_REMISE = "show_col_remise";
    public static final String COL_TPL_SHOW_COL_DESC = "show_col_desc";
    public static final String COL_TPL_SHOW_RIB = "show_rib";
    public static final String COL_TPL_BANK_NAME = "bank_name";
    public static final String COL_TPL_RIB_NUMBER = "rib_number";
    public static final String COL_TPL_BLOCKS_JSON = "blocks_json";
    public static final String COL_TPL_UPDATED_AT = "updated_at";

    // Table: Categories
    public static final String TABLE_CATEGORIES = "categories";
    public static final String COL_CAT_ID = "id";
    public static final String COL_CAT_NAME = "name";

    // Table: Invoice Categories (Dedicated to Invoices)
    public static final String TABLE_INVOICE_CATEGORIES = "invoice_categories";
    public static final String COL_INV_CAT_ID = "id";
    public static final String COL_INV_CAT_NAME = "name";

    // Table: Products
    public static final String TABLE_PRODUCTS = "products";
    public static final String COL_PROD_ID = "id";
    public static final String COL_PROD_NAME = "name";
    public static final String COL_PROD_PURCHASE_PRICE = "purchase_price";
    public static final String COL_PROD_SELLING_PRICE = "selling_price";
    public static final String COL_PROD_CURRENCY = "currency";
    public static final String COL_PROD_COLOR = "color";
    public static final String COL_PROD_SIZE = "size";
    public static final String COL_PROD_DESCRIPTION = "description";
    public static final String COL_PROD_IMAGE_PATH = "image_path";
    public static final String COL_PROD_CATEGORY_ID = "category_id";
    public static final String COL_PROD_LENGTH_VAL = "length_value";
    public static final String COL_PROD_LENGTH_UNIT = "length_unit";
    public static final String COL_PROD_WIDTH_VAL = "width_value";
    public static final String COL_PROD_WIDTH_UNIT = "width_unit";
    public static final String COL_PROD_HEIGHT_VAL = "height_value";
    public static final String COL_PROD_HEIGHT_UNIT = "height_unit";
    public static final String COL_PROD_WEIGHT_VAL = "weight_value";
    public static final String COL_PROD_WEIGHT_UNIT = "weight_unit";
    public static final String COL_PROD_VOLUME_VAL = "volume_value";
    public static final String COL_PROD_VOLUME_UNIT = "volume_unit";
    public static final String COL_PROD_IS_FAVORITE = "is_favorite";
    public static final String COL_PROD_CREATED_AT = "created_at";

    // Table: Credits
    public static final String TABLE_CREDITS = "credits";
    public static final String COL_CREDIT_ID = "id";
    public static final String COL_CREDIT_TYPE = "type";
    public static final String COL_CREDIT_TITLE = "title";
    public static final String COL_CREDIT_PERSON = "person_name";
    public static final String COL_CREDIT_AMOUNT = "amount";
    public static final String COL_CREDIT_CURRENCY = "currency";
    public static final String COL_CREDIT_DATE = "credit_date";
    public static final String COL_CREDIT_DUE_DATE = "due_date";
    public static final String COL_CREDIT_DUE_MILLIS = "due_date_millis";
    public static final String COL_CREDIT_IMAGE_PATH = "invoice_image_path";
    public static final String COL_CREDIT_IS_PAID = "is_paid";
    public static final String COL_CREDIT_NOTES = "notes";
    public static final String COL_CREDIT_IS_FAVORITE = "is_favorite";
    public static final String COL_CREDIT_CREATED_AT = "created_at";

    // Table: Invoices (Independent Purchase Receipts)
    public static final String TABLE_INVOICES = "invoices";
    public static final String COL_INV_ID = "id";
    public static final String COL_INV_SUPPLIER = "supplier_name";
    public static final String COL_INV_TITLE = "title";
    public static final String COL_INV_AMOUNT = "amount";
    public static final String COL_INV_CURRENCY = "currency";
    public static final String COL_INV_DATE = "invoice_date";
    public static final String COL_INV_DATE_MILLIS = "invoice_date_millis";
    public static final String COL_INV_IMAGE_PATH = "image_path";
    public static final String COL_INV_NOTES = "notes";
    public static final String COL_INV_CATEGORY_NAME = "category_name";
    public static final String COL_INV_IS_FAVORITE = "is_favorite";
    public static final String COL_INV_CREATED_AT = "created_at";

    // Table: Product Images
    public static final String TABLE_PRODUCT_IMAGES = "product_images";
    public static final String COL_IMG_ID = "id";
    public static final String COL_IMG_PROD_ID = "product_id";
    public static final String COL_IMG_PATH = "image_path";
    public static final String COL_IMG_IS_PRIMARY = "is_primary";
    public static final String COL_IMG_CREATED_AT = "created_at";

    // Table: Deleted Products Archive
    public static final String TABLE_DELETED_PRODUCTS = "deleted_products";
    public static final String COL_DEL_ID = "id";
    public static final String COL_DEL_ORIGINAL_ID = "original_product_id";
    public static final String COL_DEL_NAME = "name";
    public static final String COL_DEL_PURCHASE_PRICE = "purchase_price";
    public static final String COL_DEL_SELLING_PRICE = "selling_price";
    public static final String COL_DEL_COLOR = "color";
    public static final String COL_DEL_SIZE = "size";
    public static final String COL_DEL_IMAGE_PATH = "image_path";
    public static final String COL_DEL_CATEGORY_NAME = "category_name";
    public static final String COL_DEL_MEASUREMENTS_JSON = "measurements_json";
    public static final String COL_DEL_IMAGES_JSON = "images_json";
    public static final String COL_DEL_DELETED_AT = "deleted_at";

    // Table: Backup History
    public static final String TABLE_BACKUP_HISTORY = "backup_history";
    public static final String COL_BK_ID = "id";
    public static final String COL_BK_NAME = "backup_name";
    public static final String COL_BK_TYPE = "backup_type"; // "LOCAL" or "GOOGLE_DRIVE"
    public static final String COL_BK_FILE_PATH = "file_path";
    public static final String COL_BK_FILE_SIZE = "file_size";
    public static final String COL_BK_PROD_COUNT = "product_count";
    public static final String COL_BK_CAT_COUNT = "category_count";
    public static final String COL_BK_CREATED_AT = "created_at";
    public static final String COL_BK_DRIVE_FILE_ID = "drive_file_id";
    public static final String COL_BK_IS_CLOUD = "is_cloud";

    // Table: Change Log
    public static final String TABLE_CHANGE_LOG = "change_log";
    public static final String COL_LOG_ID = "id";
    public static final String COL_LOG_ACTION = "action_type";
    public static final String COL_LOG_TABLE = "table_name";
    public static final String COL_LOG_RECORD_ID = "record_id";
    public static final String COL_LOG_DESC = "description";
    public static final String COL_LOG_TIMESTAMP = "timestamp";
    public static final String COL_LOG_IS_SYNCED = "is_synced";

    private static DatabaseHelper instance;
    private final Context appContext;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        this.appContext = context.getApplicationContext();
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (!db.isReadOnly()) {
            db.execSQL("PRAGMA foreign_keys=ON;");
            safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_INSTALLMENT_PRICE, "REAL DEFAULT 0");
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. Categories
        db.execSQL("CREATE TABLE " + TABLE_CATEGORIES + " ("
                + COL_CAT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_CAT_NAME + " TEXT NOT NULL UNIQUE"
                + ");");

        // 2. Products
        db.execSQL("CREATE TABLE " + TABLE_PRODUCTS + " ("
                + COL_PROD_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_PROD_NAME + " TEXT NOT NULL, "
                + COL_PROD_PURCHASE_PRICE + " REAL NOT NULL, "
                + COL_PROD_SELLING_PRICE + " REAL NOT NULL, "
                + COL_PROD_CURRENCY + " TEXT DEFAULT 'درهم', "
                + COL_PROD_COLOR + " TEXT, "
                + COL_PROD_SIZE + " TEXT, "
                + COL_PROD_DESCRIPTION + " TEXT, "
                + COL_PROD_IMAGE_PATH + " TEXT, "
                + COL_PROD_CATEGORY_ID + " INTEGER NOT NULL, "
                + COL_PROD_LENGTH_VAL + " REAL, "
                + COL_PROD_LENGTH_UNIT + " TEXT, "
                + COL_PROD_WIDTH_VAL + " REAL, "
                + COL_PROD_WIDTH_UNIT + " TEXT, "
                + COL_PROD_HEIGHT_VAL + " REAL, "
                + COL_PROD_HEIGHT_UNIT + " TEXT, "
                + COL_PROD_WEIGHT_VAL + " REAL, "
                + COL_PROD_WEIGHT_UNIT + " TEXT, "
                + COL_PROD_VOLUME_VAL + " REAL, "
                + COL_PROD_VOLUME_UNIT + " TEXT, "
                + COL_PROD_IS_FAVORITE + " INTEGER DEFAULT 0, "
                + COL_PROD_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "FOREIGN KEY (" + COL_PROD_CATEGORY_ID + ") REFERENCES "
                + TABLE_CATEGORIES + "(" + COL_CAT_ID + ") ON DELETE RESTRICT"
                + ");");

        // 3. Product Images
        db.execSQL("CREATE TABLE " + TABLE_PRODUCT_IMAGES + " ("
                + COL_IMG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_IMG_PROD_ID + " INTEGER NOT NULL, "
                + COL_IMG_PATH + " TEXT NOT NULL, "
                + COL_IMG_IS_PRIMARY + " INTEGER DEFAULT 0, "
                + COL_IMG_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "FOREIGN KEY (" + COL_IMG_PROD_ID + ") REFERENCES "
                + TABLE_PRODUCTS + "(" + COL_PROD_ID + ") ON DELETE CASCADE"
                + ");");

        // 4. Deleted Products Archive
        db.execSQL("CREATE TABLE " + TABLE_DELETED_PRODUCTS + " ("
                + COL_DEL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DEL_ORIGINAL_ID + " INTEGER, "
                + COL_DEL_NAME + " TEXT NOT NULL, "
                + COL_DEL_PURCHASE_PRICE + " REAL, "
                + COL_DEL_SELLING_PRICE + " REAL, "
                + COL_DEL_COLOR + " TEXT, "
                + COL_DEL_SIZE + " TEXT, "
                + COL_DEL_IMAGE_PATH + " TEXT, "
                + COL_DEL_CATEGORY_NAME + " TEXT, "
                + COL_DEL_MEASUREMENTS_JSON + " TEXT, "
                + COL_DEL_IMAGES_JSON + " TEXT, "
                + COL_DEL_DELETED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");");

        // 5. Backup History
        db.execSQL("CREATE TABLE " + TABLE_BACKUP_HISTORY + " ("
                + COL_BK_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_BK_NAME + " TEXT, "
                + COL_BK_TYPE + " TEXT, "
                + COL_BK_FILE_PATH + " TEXT, "
                + COL_BK_FILE_SIZE + " INTEGER, "
                + COL_BK_PROD_COUNT + " INTEGER, "
                + COL_BK_CAT_COUNT + " INTEGER, "
                + COL_BK_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + COL_BK_DRIVE_FILE_ID + " TEXT, "
                + COL_BK_IS_CLOUD + " INTEGER DEFAULT 0"
                + ");");

        // 6. Change Log
        db.execSQL("CREATE TABLE " + TABLE_CHANGE_LOG + " ("
                + COL_LOG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_LOG_ACTION + " TEXT, "
                + COL_LOG_TABLE + " TEXT, "
                + COL_LOG_RECORD_ID + " INTEGER, "
                + COL_LOG_DESC + " TEXT, "
                + COL_LOG_TIMESTAMP + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + COL_LOG_IS_SYNCED + " INTEGER DEFAULT 0"
                + ");");

        // 7. Credits and Invoices
        db.execSQL("CREATE TABLE " + TABLE_CREDITS + " ("
                + COL_CREDIT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_CREDIT_TYPE + " TEXT NOT NULL, "
                + COL_CREDIT_TITLE + " TEXT, "
                + COL_CREDIT_PERSON + " TEXT, "
                + COL_CREDIT_AMOUNT + " REAL DEFAULT 0, "
                + COL_CREDIT_CURRENCY + " TEXT DEFAULT 'درهم', "
                + COL_CREDIT_DATE + " TEXT, "
                + COL_CREDIT_DUE_DATE + " TEXT, "
                + COL_CREDIT_DUE_MILLIS + " INTEGER DEFAULT 0, "
                + COL_CREDIT_IMAGE_PATH + " TEXT, "
                + COL_CREDIT_IS_PAID + " INTEGER DEFAULT 0, "
                + COL_CREDIT_NOTES + " TEXT, "
                + COL_CREDIT_IS_FAVORITE + " INTEGER DEFAULT 0, "
                + COL_CREDIT_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");");

        // 8. Invoices (Dedicated Purchase Receipts)
        db.execSQL("CREATE TABLE " + TABLE_INVOICES + " ("
                + COL_INV_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_INV_SUPPLIER + " TEXT NOT NULL, "
                + COL_INV_TITLE + " TEXT, "
                + COL_INV_AMOUNT + " REAL DEFAULT 0, "
                + COL_INV_CURRENCY + " TEXT DEFAULT 'درهم', "
                + COL_INV_DATE + " TEXT, "
                + COL_INV_DATE_MILLIS + " INTEGER DEFAULT 0, "
                + COL_INV_IMAGE_PATH + " TEXT NOT NULL, "
                + COL_INV_NOTES + " TEXT, "
                + COL_INV_CATEGORY_NAME + " TEXT, "
                + COL_INV_IS_FAVORITE + " INTEGER DEFAULT 0, "
                + COL_INV_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");");

        // 9. Invoice Categories (Dedicated to Invoices)
        db.execSQL("CREATE TABLE " + TABLE_INVOICE_CATEGORIES + " ("
                + COL_INV_CAT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_INV_CAT_NAME + " TEXT NOT NULL UNIQUE, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                + ");");

        applyV7Schema(db);
        applyV9TaxInvoiceSchema(db);
        applyV10EditorSchema(db);
        applyV12SupplierPurchasesSchema(db);
        applyV13BatchAndTaxAllocationMigration(db);
        applyV14FixLegacyBatchModes(db);
        applyV15ProductSuppliersMigration(db);
        applyV18CustomerPaymentsMigration(db);
        applyV19CustomerDomainSeparation(db);
        applyV20PosterBackgroundsSchema(db);
        applyV21SavedPostersSchema(db);
        seedDefaultCategories(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_LENGTH_VAL + " REAL;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_LENGTH_UNIT + " TEXT;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_WIDTH_VAL + " REAL;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_WIDTH_UNIT + " TEXT;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_HEIGHT_VAL + " REAL;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_HEIGHT_UNIT + " TEXT;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_WEIGHT_VAL + " REAL;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_WEIGHT_UNIT + " TEXT;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_VOLUME_VAL + " REAL;");
            db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_VOLUME_UNIT + " TEXT;");
        }
        if (oldVersion < 3) {
            // Create product_images, deleted_products, backup_history, change_log if missing
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_PRODUCT_IMAGES + " ("
                    + COL_IMG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_IMG_PROD_ID + " INTEGER NOT NULL, "
                    + COL_IMG_PATH + " TEXT NOT NULL, "
                    + COL_IMG_IS_PRIMARY + " INTEGER DEFAULT 0, "
                    + COL_IMG_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");");

            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_DELETED_PRODUCTS + " ("
                    + COL_DEL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_DEL_ORIGINAL_ID + " INTEGER, "
                    + COL_DEL_NAME + " TEXT NOT NULL, "
                    + COL_DEL_PURCHASE_PRICE + " REAL, "
                    + COL_DEL_SELLING_PRICE + " REAL, "
                    + COL_DEL_COLOR + " TEXT, "
                    + COL_DEL_SIZE + " TEXT, "
                    + COL_DEL_IMAGE_PATH + " TEXT, "
                    + COL_DEL_CATEGORY_NAME + " TEXT, "
                    + COL_DEL_MEASUREMENTS_JSON + " TEXT, "
                    + COL_DEL_IMAGES_JSON + " TEXT, "
                    + COL_DEL_DELETED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");");

            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_BACKUP_HISTORY + " ("
                    + COL_BK_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_BK_NAME + " TEXT, "
                    + COL_BK_TYPE + " TEXT, "
                    + COL_BK_FILE_PATH + " TEXT, "
                    + COL_BK_FILE_SIZE + " INTEGER, "
                    + COL_BK_PROD_COUNT + " INTEGER, "
                    + COL_BK_CAT_COUNT + " INTEGER, "
                    + COL_BK_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + COL_BK_DRIVE_FILE_ID + " TEXT, "
                    + COL_BK_IS_CLOUD + " INTEGER DEFAULT 0"
                    + ");");

            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CHANGE_LOG + " ("
                    + COL_LOG_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_LOG_ACTION + " TEXT, "
                    + COL_LOG_TABLE + " TEXT, "
                    + COL_LOG_RECORD_ID + " INTEGER, "
                    + COL_LOG_DESC + " TEXT, "
                    + COL_LOG_TIMESTAMP + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + COL_LOG_IS_SYNCED + " INTEGER DEFAULT 0"
                    + ");");
        }
        if (oldVersion < 4) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_CURRENCY + " TEXT DEFAULT 'درهم';");
            } catch (Exception ignored) {
            }
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CREDITS + " ("
                    + COL_CREDIT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_CREDIT_TYPE + " TEXT NOT NULL, "
                    + COL_CREDIT_TITLE + " TEXT, "
                    + COL_CREDIT_PERSON + " TEXT, "
                    + COL_CREDIT_AMOUNT + " REAL DEFAULT 0, "
                    + COL_CREDIT_CURRENCY + " TEXT DEFAULT 'درهم', "
                    + COL_CREDIT_DATE + " TEXT, "
                    + COL_CREDIT_DUE_DATE + " TEXT, "
                    + COL_CREDIT_DUE_MILLIS + " INTEGER DEFAULT 0, "
                    + COL_CREDIT_IMAGE_PATH + " TEXT, "
                    + COL_CREDIT_IS_PAID + " INTEGER DEFAULT 0, "
                    + COL_CREDIT_NOTES + " TEXT, "
                    + COL_CREDIT_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");");
        }
        if (oldVersion < 5) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_IS_FAVORITE + " INTEGER DEFAULT 0;");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE " + TABLE_CREDITS + " ADD COLUMN " + COL_CREDIT_IS_FAVORITE + " INTEGER DEFAULT 0;");
            } catch (Exception ignored) {
            }
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_INVOICES + " ("
                    + COL_INV_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_INV_SUPPLIER + " TEXT NOT NULL, "
                    + COL_INV_TITLE + " TEXT, "
                    + COL_INV_AMOUNT + " REAL DEFAULT 0, "
                    + COL_INV_CURRENCY + " TEXT DEFAULT 'درهم', "
                    + COL_INV_DATE + " TEXT, "
                    + COL_INV_DATE_MILLIS + " INTEGER DEFAULT 0, "
                    + COL_INV_IMAGE_PATH + " TEXT NOT NULL, "
                    + COL_INV_NOTES + " TEXT, "
                    + COL_INV_IS_FAVORITE + " INTEGER DEFAULT 0, "
                    + COL_INV_CREATED_AT + " TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");");
        }
        if (oldVersion < 6) {
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_INVOICE_CATEGORIES + " ("
                    + COL_INV_CAT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + COL_INV_CAT_NAME + " TEXT NOT NULL UNIQUE, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");");
            try {
                db.execSQL("ALTER TABLE " + TABLE_INVOICES + " ADD COLUMN " + COL_INV_CATEGORY_NAME + " TEXT;");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE " + TABLE_PRODUCTS + " ADD COLUMN " + COL_PROD_DESCRIPTION + " TEXT;");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 7) {
            applyV7Schema(db);
        }
        if (oldVersion < 9) {
            applyV9TaxInvoiceSchema(db);
        }
        if (oldVersion < 10) {
            applyV10EditorSchema(db);
        }
        if (oldVersion < 11) {
            applyV11ApprovedTemplateMigration(db);
        }
        if (oldVersion < 12) {
            applyV12SupplierPurchasesSchema(db);
        }
        if (oldVersion < 13) {
            applyV13BatchAndTaxAllocationMigration(db);
        }
        if (oldVersion < 14) {
            applyV14FixLegacyBatchModes(db);
        }
        if (oldVersion < 15) {
            applyV15ProductSuppliersMigration(db);
        }
        if (oldVersion < 16) {
            ensurePerformanceIndexes(db);
        }
        if (oldVersion < 17) {
            applyV17DeliveryNoteMigration(db);
        }
        if (oldVersion < 18) {
            applyV18CustomerPaymentsMigration(db);
        }
        if (oldVersion < 19) {
            applyV19CustomerDomainSeparation(db);
        }
        if (oldVersion < 20) {
            applyV20PosterBackgroundsSchema(db);
        }
        if (oldVersion < 21) {
            applyV21SavedPostersSchema(db);
        }
    }

    private void applyV21SavedPostersSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SAVED_POSTERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "product_id INTEGER NOT NULL DEFAULT -1, "
                + "title TEXT, "
                + "style_id TEXT NOT NULL, "
                + "background_asset_id TEXT, "
                + "preserved_bg_path TEXT, "
                + "product_image_path TEXT, "
                + "aspect_ratio TEXT NOT NULL DEFAULT '4:5', "
                + "canvas_width INTEGER NOT NULL DEFAULT 1080, "
                + "canvas_height INTEGER NOT NULL DEFAULT 1350, "
                + "rtl INTEGER NOT NULL DEFAULT 0, "
                + "elements_json TEXT NOT NULL, "
                + "updated_at INTEGER NOT NULL DEFAULT 0"
                + ");");
    }

    private void applyV20PosterBackgroundsSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_POSTER_BACKGROUNDS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "asset_id TEXT NOT NULL UNIQUE, "
                + "title_en TEXT NOT NULL, "
                + "title_fr TEXT NOT NULL, "
                + "title_ar TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "image_path TEXT, "
                + "thumb_path TEXT, "
                + "width INTEGER NOT NULL DEFAULT 1080, "
                + "height INTEGER NOT NULL DEFAULT 1350, "
                + "aspect_ratio TEXT NOT NULL DEFAULT '4:5', "
                + "palette_hex TEXT, "
                + "source TEXT NOT NULL, "
                + "author TEXT, "
                + "license_info TEXT NOT NULL, "
                + "source_url TEXT, "
                + "style_spec TEXT, "
                + "download_status TEXT NOT NULL DEFAULT 'AVAILABLE', "
                + "is_favorite INTEGER NOT NULL DEFAULT 0, "
                + "last_used_at INTEGER NOT NULL DEFAULT 0, "
                + "is_used_in_poster INTEGER NOT NULL DEFAULT 0, "
                + "created_at INTEGER NOT NULL DEFAULT 0"
                + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_poster_bg_cat ON "
                + TABLE_POSTER_BACKGROUNDS + "(category);");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_poster_bg_status ON "
                + TABLE_POSTER_BACKGROUNDS + "(download_status);");
    }

    private void applyV19CustomerDomainSeparation(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_TAX_CUSTOMERS, "customer_domain", "TEXT DEFAULT 'TAX_INVOICE'");
        // Preserve existing Tax Invoice customers as TAX_INVOICE; classify receipt-only customers safely
        db.execSQL("UPDATE " + TABLE_TAX_CUSTOMERS
                + " SET customer_domain = 'PAYMENT_RECEIPT'"
                + " WHERE id IN (SELECT DISTINCT " + COL_SI_CUSTOMER_ID + " FROM " + TABLE_SALES_INVOICES
                + " WHERE " + COL_SI_CUSTOMER_ID + " > 0)"
                + " AND id NOT IN (SELECT DISTINCT customer_id FROM " + TABLE_TAX_INVOICES
                + " WHERE customer_id > 0);");
    }

    private void applyV18CustomerPaymentsMigration(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_CUSTOMER_ID, "INTEGER DEFAULT 0");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_LINKED_TAX_INVOICE_ID, "INTEGER DEFAULT 0");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_REMAINING_AMOUNT, "REAL DEFAULT 0");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CUSTOMER_PAYMENTS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "customer_id INTEGER DEFAULT 0, "
                + "tax_invoice_id INTEGER DEFAULT 0, "
                + "sales_invoice_id INTEGER DEFAULT 0, "
                + "receipt_number TEXT, "
                + "amount REAL NOT NULL DEFAULT 0, "
                + "payment_method TEXT, "
                + "payment_date TEXT, "
                + "notes TEXT, "
                + "idempotency_key TEXT UNIQUE, "
                + "created_at_millis INTEGER DEFAULT 0"
                + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_customer_payments_cust ON "
                + TABLE_CUSTOMER_PAYMENTS + "(customer_id);");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_customer_payments_tax ON "
                + TABLE_CUSTOMER_PAYMENTS + "(tax_invoice_id);");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_customer_payments_sales ON "
                + TABLE_CUSTOMER_PAYMENTS + "(sales_invoice_id);");
    }

    private void applyV17DeliveryNoteMigration(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_DOC_TYPE, "TEXT DEFAULT 'BON_COMMANDE'");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_DELIVERY_DATE, "TEXT");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_RELATED_INVOICE_REF, "TEXT");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_DELIVERY_LOCATION, "TEXT");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_RECEIVER_NAME, "TEXT");
        safeAddColumn(db, TABLE_SALES_INVOICES, COL_SI_RECEIVER_CONFIRMED, "INTEGER DEFAULT 0");
        safeAddColumn(db, TABLE_SALES_INVOICE_ITEMS, COL_SII_REQUESTED_QTY, "INTEGER DEFAULT 0");
    }

    private void ensurePerformanceIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_favorite ON "
                + TABLE_PRODUCTS + "(" + COL_PROD_IS_FAVORITE + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_category ON "
                + TABLE_PRODUCTS + "(" + COL_PROD_CATEGORY_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_product_images_prod ON "
                + TABLE_PRODUCT_IMAGES + "(" + COL_IMG_PROD_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_supplier_tx_sup_type ON "
                + TABLE_SUPPLIER_TRANSACTIONS + "(" + COL_ST_SUPPLIER_ID + ", " + COL_ST_TYPE + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sales_invoices_status ON "
                + TABLE_SALES_INVOICES + "(" + COL_SI_STATUS + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sales_items_invoice ON "
                + TABLE_SALES_INVOICE_ITEMS + "(" + COL_SII_INVOICE_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tax_items_invoice ON "
                + TABLE_TAX_INVOICE_ITEMS + "(tax_invoice_id);");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_credits_paid_created ON "
                + TABLE_CREDITS + "(" + COL_CREDIT_IS_PAID + ", " + COL_CREDIT_CREATED_AT + ");");
    }

    private void applyV15ProductSuppliersMigration(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_PRODUCT_SUPPLIERS + " ("
                + COL_PS_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_PS_PRODUCT_ID + " INTEGER NOT NULL, "
                + COL_PS_SUPPLIER_ID + " INTEGER NOT NULL, "
                + COL_PS_IS_ACTIVE + " INTEGER NOT NULL DEFAULT 1, "
                + COL_PS_CREATED_AT + " INTEGER NOT NULL DEFAULT 0, "
                + "UNIQUE(" + COL_PS_PRODUCT_ID + ", " + COL_PS_SUPPLIER_ID + "), "
                + "FOREIGN KEY (" + COL_PS_PRODUCT_ID + ") REFERENCES "
                + TABLE_PRODUCTS + "(" + COL_PROD_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY (" + COL_PS_SUPPLIER_ID + ") REFERENCES "
                + TABLE_SUPPLIERS + "(" + COL_SUP_ID + ") ON DELETE RESTRICT"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ps_product_active ON "
                + TABLE_PRODUCT_SUPPLIERS + "(" + COL_PS_PRODUCT_ID + ", " + COL_PS_IS_ACTIVE + ");");

        long now = System.currentTimeMillis();
        // Backfill from existing products.supplier_id
        db.execSQL("INSERT OR IGNORE INTO " + TABLE_PRODUCT_SUPPLIERS + " ("
                + COL_PS_PRODUCT_ID + ", " + COL_PS_SUPPLIER_ID + ", " + COL_PS_IS_ACTIVE + ", " + COL_PS_CREATED_AT + ") "
                + "SELECT " + COL_PROD_ID + ", " + COL_PROD_SUPPLIER_ID + ", 1, " + now
                + " FROM " + TABLE_PRODUCTS
                + " WHERE " + COL_PROD_SUPPLIER_ID + " IS NOT NULL AND " + COL_PROD_SUPPLIER_ID + " > 0;");

        // Backfill from all historical supplier_product_purchases
        db.execSQL("INSERT OR IGNORE INTO " + TABLE_PRODUCT_SUPPLIERS + " ("
                + COL_PS_PRODUCT_ID + ", " + COL_PS_SUPPLIER_ID + ", " + COL_PS_IS_ACTIVE + ", " + COL_PS_CREATED_AT + ") "
                + "SELECT DISTINCT " + COL_SP_PRODUCT_ID + ", " + COL_SP_SUPPLIER_ID + ", 1, " + now
                + " FROM " + TABLE_SUPPLIER_PURCHASES + ";");
    }

    private void applyV14FixLegacyBatchModes(SQLiteDatabase db) {
        // Fix any v12 auto-migrated batches whose supplier uses DEFERRED_ON_SALE
        db.execSQL("UPDATE " + TABLE_SUPPLIER_PURCHASES
                + " SET " + COL_SP_PAYMENT_MODE_SNAP + " = 'DEFERRED_ON_SALE', "
                + COL_SP_PAYABLE_GENERATED + " = ROUND(" + COL_SP_SOLD_QTY + " * " + COL_SP_UNIT_COST + ", 2), "
                + COL_SP_AMOUNT_PAID + " = 0, "
                + COL_SP_PAYMENT_STATUS + " = 'UNPAID' "
                + "WHERE " + COL_SP_NOTE + " = 'ترحيل تلقائي للمخزون السابق' "
                + "AND " + COL_SP_SUPPLIER_ID + " IN (SELECT " + COL_SUP_ID + " FROM " + TABLE_SUPPLIERS
                + " WHERE " + COL_SUP_PAYMENT_MODE + " = 'DEFERRED_ON_SALE')");
    }

    private void applyV13BatchAndTaxAllocationMigration(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_STOCK_SALE_ALLOCATIONS, COL_SSA_SOURCE_TYPE, "TEXT DEFAULT 'SALES_INVOICE'");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_ssa_unique_source_item_purchase ON "
                + TABLE_STOCK_SALE_ALLOCATIONS + "("
                + COL_SSA_SOURCE_TYPE + ", " + COL_SSA_ITEM_ID + ", " + COL_SSA_PURCHASE_ID + ");");

        // Ensure any product with a linked supplier and stock has a traceable purchase batch respecting supplier payment_mode
        long now = System.currentTimeMillis();
        Cursor c = db.rawQuery(
                "SELECT p." + COL_PROD_ID + ", p." + COL_PROD_SUPPLIER_ID + ", p." + COL_PROD_STOCK_QTY
                        + ", p." + COL_PROD_PURCHASE_PRICE
                        + " FROM " + TABLE_PRODUCTS + " p"
                        + " WHERE p." + COL_PROD_SUPPLIER_ID + " IS NOT NULL AND p." + COL_PROD_SUPPLIER_ID + " > 0"
                        + " AND p." + COL_PROD_STOCK_QTY + " > 0"
                        + " AND NOT EXISTS (SELECT 1 FROM " + TABLE_SUPPLIER_PURCHASES + " sp WHERE sp." + COL_SP_PRODUCT_ID + " = p." + COL_PROD_ID + ")",
                null);
        while (c.moveToNext()) {
            long prodId = c.getLong(0);
            long supId = c.getLong(1);
            int stockQty = c.getInt(2);
            double unitCost = Math.max(0.0, c.getDouble(3));
            SupplierPurchaseDao.insertInitialBatchInTransaction(db, supId, prodId, stockQty, unitCost, now);
        }
        c.close();
    }

    private void applyV12SupplierPurchasesSchema(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_SUPPLIERS, COL_SUP_PAYMENT_MODE, "TEXT DEFAULT 'IMMEDIATE'");
        safeAddColumn(db, TABLE_SUPPLIERS, COL_SUP_IS_ACTIVE, "INTEGER DEFAULT 1");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SUPPLIER_PURCHASES + " ("
                + COL_SP_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SP_SUPPLIER_ID + " INTEGER NOT NULL, "
                + COL_SP_PRODUCT_ID + " INTEGER NOT NULL, "
                + COL_SP_SUPPLIED_QTY + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SP_REMAINING_QTY + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SP_SOLD_QTY + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SP_UNIT_COST + " REAL NOT NULL DEFAULT 0, "
                + COL_SP_TOTAL_COST + " REAL NOT NULL DEFAULT 0, "
                + COL_SP_PAYMENT_MODE_SNAP + " TEXT NOT NULL DEFAULT 'IMMEDIATE', "
                + COL_SP_PAYMENT_TERM_SNAP + " TEXT, "
                + COL_SP_AMOUNT_PAID + " REAL NOT NULL DEFAULT 0, "
                + COL_SP_PAYABLE_GENERATED + " REAL NOT NULL DEFAULT 0, "
                + COL_SP_PAYMENT_STATUS + " TEXT NOT NULL DEFAULT 'UNPAID', "
                + COL_SP_PURCHASE_DATE + " TEXT, "
                + COL_SP_PURCHASE_MILLIS + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SP_NOTE + " TEXT, "
                + COL_SP_CREATED_AT + " INTEGER NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (" + COL_SP_SUPPLIER_ID + ") REFERENCES "
                + TABLE_SUPPLIERS + "(" + COL_SUP_ID + ") ON DELETE RESTRICT, "
                + "FOREIGN KEY (" + COL_SP_PRODUCT_ID + ") REFERENCES "
                + TABLE_PRODUCTS + "(" + COL_PROD_ID + ") ON DELETE CASCADE"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sp_product_fifo ON "
                + TABLE_SUPPLIER_PURCHASES + "(" + COL_SP_PRODUCT_ID + ", " + COL_SP_PURCHASE_MILLIS + ", " + COL_SP_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sp_supplier ON "
                + TABLE_SUPPLIER_PURCHASES + "(" + COL_SP_SUPPLIER_ID + ", " + COL_SP_PURCHASE_MILLIS + ");");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_STOCK_SALE_ALLOCATIONS + " ("
                + COL_SSA_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SSA_INVOICE_ID + " INTEGER NOT NULL, "
                + COL_SSA_ITEM_ID + " INTEGER NOT NULL, "
                + COL_SSA_PRODUCT_ID + " INTEGER NOT NULL, "
                + COL_SSA_PURCHASE_ID + " INTEGER NOT NULL, "
                + COL_SSA_SUPPLIER_ID + " INTEGER NOT NULL, "
                + COL_SSA_QTY_ALLOCATED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SSA_QTY_RETURNED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_SSA_UNIT_COST_SNAP + " REAL NOT NULL DEFAULT 0, "
                + COL_SSA_PAYABLE_DELTA + " REAL NOT NULL DEFAULT 0, "
                + COL_SSA_CREATED_AT + " INTEGER NOT NULL DEFAULT 0, "
                + "UNIQUE(" + COL_SSA_ITEM_ID + ", " + COL_SSA_PURCHASE_ID + "), "
                + "FOREIGN KEY (" + COL_SSA_PURCHASE_ID + ") REFERENCES "
                + TABLE_SUPPLIER_PURCHASES + "(" + COL_SP_ID + ") ON DELETE RESTRICT"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ssa_invoice ON "
                + TABLE_STOCK_SALE_ALLOCATIONS + "(" + COL_SSA_INVOICE_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ssa_purchase ON "
                + TABLE_STOCK_SALE_ALLOCATIONS + "(" + COL_SSA_PURCHASE_ID + ");");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SUPPLIER_PAYMENT_ALLOCATIONS + " ("
                + COL_SPA_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SPA_TRANSACTION_ID + " INTEGER NOT NULL, "
                + COL_SPA_SUPPLIER_ID + " INTEGER NOT NULL, "
                + COL_SPA_PURCHASE_ID + " INTEGER NOT NULL, "
                + COL_SPA_ALLOCATED_AMOUNT + " REAL NOT NULL DEFAULT 0, "
                + COL_SPA_CREATED_AT + " INTEGER NOT NULL DEFAULT 0, "
                + "UNIQUE(" + COL_SPA_TRANSACTION_ID + ", " + COL_SPA_PURCHASE_ID + "), "
                + "FOREIGN KEY (" + COL_SPA_TRANSACTION_ID + ") REFERENCES "
                + TABLE_SUPPLIER_TRANSACTIONS + "(" + COL_ST_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY (" + COL_SPA_PURCHASE_ID + ") REFERENCES "
                + TABLE_SUPPLIER_PURCHASES + "(" + COL_SP_ID + ") ON DELETE RESTRICT"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_spa_tx ON "
                + TABLE_SUPPLIER_PAYMENT_ALLOCATIONS + "(" + COL_SPA_TRANSACTION_ID + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_spa_purchase ON "
                + TABLE_SUPPLIER_PAYMENT_ALLOCATIONS + "(" + COL_SPA_PURCHASE_ID + ");");

        // Backfill legacy single-supplier products into initial traceable stock batches (idempotent)
        long now = System.currentTimeMillis();
        Cursor legacyCursor = db.rawQuery(
                "SELECT p." + COL_PROD_ID + ", p." + COL_PROD_SUPPLIER_ID + ", p." + COL_PROD_STOCK_QTY
                        + ", p." + COL_PROD_PURCHASE_PRICE
                        + " FROM " + TABLE_PRODUCTS + " p"
                        + " WHERE p." + COL_PROD_SUPPLIER_ID + " IS NOT NULL AND p." + COL_PROD_SUPPLIER_ID + " > 0"
                        + " AND p." + COL_PROD_STOCK_QTY + " > 0"
                        + " AND NOT EXISTS (SELECT 1 FROM " + TABLE_SUPPLIER_PURCHASES + " sp WHERE sp." + COL_SP_PRODUCT_ID + " = p." + COL_PROD_ID + ")",
                null);
        if (legacyCursor != null) {
            while (legacyCursor.moveToNext()) {
                long prodId = legacyCursor.getLong(0);
                long supId = legacyCursor.getLong(1);
                int stockQty = legacyCursor.getInt(2);
                double unitCost = Math.max(0.0, legacyCursor.getDouble(3));
                double totalCost = Math.round(unitCost * stockQty * 100.0) / 100.0;

                ContentValues cv = new ContentValues();
                cv.put(COL_SP_SUPPLIER_ID, supId);
                cv.put(COL_SP_PRODUCT_ID, prodId);
                cv.put(COL_SP_SUPPLIED_QTY, stockQty);
                cv.put(COL_SP_REMAINING_QTY, stockQty);
                cv.put(COL_SP_SOLD_QTY, 0);
                cv.put(COL_SP_UNIT_COST, unitCost);
                cv.put(COL_SP_TOTAL_COST, totalCost);
                cv.put(COL_SP_PAYMENT_MODE_SNAP, "IMMEDIATE");
                cv.put(COL_SP_PAYMENT_TERM_SNAP, "مخزون سابق");
                cv.put(COL_SP_AMOUNT_PAID, totalCost);
                cv.put(COL_SP_PAYABLE_GENERATED, totalCost);
                cv.put(COL_SP_PAYMENT_STATUS, "PAID");
                cv.put(COL_SP_PURCHASE_DATE, "");
                cv.put(COL_SP_PURCHASE_MILLIS, now);
                cv.put(COL_SP_NOTE, "ترحيل تلقائي للمخزون السابق");
                cv.put(COL_SP_CREATED_AT, now);
                db.insert(TABLE_SUPPLIER_PURCHASES, null, cv);
            }
            legacyCursor.close();
        }
    }

    private void applyV10EditorSchema(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_TAX_INVOICES, "template_json_snapshot", "TEXT");
        safeAddColumn(db, TABLE_INVOICE_TEMPLATES, "editor_version", "INTEGER DEFAULT 0");
    }

    /**
     * Replaces any legacy stamped default template ("القالب الرسمي A4" with stamp) with the
     * approved stamp-free FACTURE template while preserving user-created custom templates
     * and historical tax_invoices snapshots.
     */
    private void applyV11ApprovedTemplateMigration(SQLiteDatabase db) {
        safeAddColumn(db, TABLE_INVOICE_TEMPLATES, "editor_version", "INTEGER DEFAULT 0");
        String approvedJson = FactureDefaultTemplateFactory.createApprovedFacture(
                PaperConfig.forPreset(PaperConfig.PRESET_A4)).toJsonString();
        long now = System.currentTimeMillis();

        // If user already has an active editor v1+ default template, keep their choice.
        boolean hasModernDefault = false;
        Cursor defCursor = db.rawQuery(
                "SELECT " + COL_TPL_ID + " FROM " + TABLE_INVOICE_TEMPLATES
                        + " WHERE " + COL_TPL_IS_DEFAULT + " = 1 AND COALESCE(editor_version, 0) >= 1 LIMIT 1",
                null);
        if (defCursor != null) {
            hasModernDefault = defCursor.moveToFirst();
            defCursor.close();
        }
        if (hasModernDefault) {
            return;
        }

        // Check if an approved template row already exists.
        long approvedId = -1L;
        Cursor appCursor = db.rawQuery(
                "SELECT " + COL_TPL_ID + " FROM " + TABLE_INVOICE_TEMPLATES
                        + " WHERE COALESCE(editor_version, 0) >= 1 AND " + COL_TPL_NAME + " = ? LIMIT 1",
                new String[]{"Facture Officielle (TVA)"});
        if (appCursor != null) {
            if (appCursor.moveToFirst()) {
                approvedId = appCursor.getLong(0);
            }
            appCursor.close();
        }

        if (approvedId > 0) {
            ContentValues clear = new ContentValues();
            clear.put(COL_TPL_IS_DEFAULT, 0);
            db.update(TABLE_INVOICE_TEMPLATES, clear, null, null);

            ContentValues setDef = new ContentValues();
            setDef.put(COL_TPL_IS_DEFAULT, 1);
            setDef.put(COL_TPL_SHOW_STAMP, 0);
            setDef.put(COL_TPL_UPDATED_AT, now);
            db.update(TABLE_INVOICE_TEMPLATES, setDef, COL_TPL_ID + " = ?", new String[]{String.valueOf(approvedId)});
            return;
        }

        // Detect untouched legacy stamped template by signature.
        long legacyId = -1L;
        Cursor legCursor = db.rawQuery(
                "SELECT " + COL_TPL_ID + " FROM " + TABLE_INVOICE_TEMPLATES
                        + " WHERE COALESCE(editor_version, 0) = 0 AND ("
                        + COL_TPL_BLOCKS_JSON + " LIKE '%\"stamp\"%' OR ("
                        + COL_TPL_NAME + " = 'القالب الرسمي A4' AND " + COL_TPL_SHOW_STAMP + " = 1))"
                        + " ORDER BY " + COL_TPL_IS_DEFAULT + " DESC, " + COL_TPL_ID + " ASC LIMIT 1",
                null);
        if (legCursor != null) {
            if (legCursor.moveToFirst()) {
                legacyId = legCursor.getLong(0);
            }
            legCursor.close();
        }

        ContentValues clear = new ContentValues();
        clear.put(COL_TPL_IS_DEFAULT, 0);
        db.update(TABLE_INVOICE_TEMPLATES, clear, null, null);

        ContentValues cv = new ContentValues();
        cv.put(COL_TPL_NAME, "Facture Officielle (TVA)");
        cv.put(COL_TPL_IS_DEFAULT, 1);
        cv.put(COL_TPL_PAPER_SIZE, "A4");
        cv.put(COL_TPL_THEME_PRESET, "NAVY");
        cv.put(COL_TPL_SHOW_LOGO, 1);
        cv.put(COL_TPL_SHOW_STAMP, 0);
        cv.put(COL_TPL_STAMP_PATH, "");
        cv.put(COL_TPL_SHOW_COL_DESC, 1);
        cv.put(COL_TPL_SHOW_RIB, 1);
        cv.put(COL_TPL_BLOCKS_JSON, approvedJson);
        cv.put("editor_version", 1);
        cv.put(COL_TPL_UPDATED_AT, now);

        if (legacyId > 0) {
            db.update(TABLE_INVOICE_TEMPLATES, cv, COL_TPL_ID + " = ?", new String[]{String.valueOf(legacyId)});
        } else {
            db.insert(TABLE_INVOICE_TEMPLATES, null, cv);
        }
    }

    private void applyV9TaxInvoiceSchema(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TAX_CUSTOMERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "ice TEXT, "
                + "if_number TEXT, "
                + "code TEXT, "
                + "address TEXT, "
                + "phone TEXT, "
                + "email TEXT, "
                + "customer_domain TEXT DEFAULT 'TAX_INVOICE', "
                + "created_at_millis INTEGER DEFAULT 0"
                + ");");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TAX_INVOICES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "invoice_number TEXT NOT NULL UNIQUE, "
                + "invoice_date TEXT NOT NULL, "
                + "invoice_date_millis INTEGER DEFAULT 0, "
                + "payment_method TEXT, "
                + "order_reference TEXT, "
                + "delivery_date TEXT, "
                + "payment_status TEXT DEFAULT 'PAID', "
                + "amount_paid REAL DEFAULT 0, "
                + "remaining_amount REAL DEFAULT 0, "
                + "payment_date TEXT, "
                + "due_date TEXT, "
                + "payment_reference TEXT, "
                + "include_bank_on_transfer INTEGER DEFAULT 1, "
                + "customer_id INTEGER DEFAULT 0, "
                + "customer_name TEXT, "
                + "customer_ice TEXT, "
                + "customer_if TEXT, "
                + "customer_code TEXT, "
                + "customer_address TEXT, "
                + "customer_phone TEXT, "
                + "customer_email TEXT, "
                + "discount_type TEXT DEFAULT 'FIXED', "
                + "discount_value REAL DEFAULT 0, "
                + "total_ht REAL DEFAULT 0, "
                + "total_discount REAL DEFAULT 0, "
                + "taxable_base REAL DEFAULT 0, "
                + "total_tva REAL DEFAULT 0, "
                + "total_ttc REAL DEFAULT 0, "
                + "store_snapshot_json TEXT, "
                + "store_visibility_json TEXT, "
                + "notes TEXT, "
                + "created_at_millis INTEGER DEFAULT 0"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tax_invoices_created ON "
                + TABLE_TAX_INVOICES + "(created_at_millis);");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TAX_INVOICE_ITEMS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "tax_invoice_id INTEGER NOT NULL, "
                + "product_id INTEGER DEFAULT 0, "
                + "designation TEXT NOT NULL, "
                + "quantity REAL DEFAULT 1, "
                + "unit TEXT, "
                + "unit_price REAL DEFAULT 0, "
                + "discount_type TEXT DEFAULT 'FIXED', "
                + "discount_value REAL DEFAULT 0, "
                + "vat_rate REAL DEFAULT 20, "
                + "is_exempt INTEGER DEFAULT 0, "
                + "line_ht REAL DEFAULT 0, "
                + "line_discount REAL DEFAULT 0, "
                + "line_net_ht REAL DEFAULT 0, "
                + "line_tva REAL DEFAULT 0, "
                + "line_ttc REAL DEFAULT 0, "
                + "FOREIGN KEY (tax_invoice_id) REFERENCES "
                + TABLE_TAX_INVOICES + "(id) ON DELETE CASCADE"
                + ");");
    }

    private void applyV7Schema(SQLiteDatabase db) {
        // 1. Suppliers
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SUPPLIERS + " ("
                + COL_SUP_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SUP_NAME + " TEXT NOT NULL, "
                + COL_SUP_PHONE + " TEXT NOT NULL, "
                + COL_SUP_COMPANY + " TEXT, "
                + COL_SUP_ADDRESS + " TEXT, "
                + COL_SUP_EXTRA_CONTACT + " TEXT, "
                + COL_SUP_PAYMENT_TERM + " TEXT DEFAULT 'دفع آجل', "
                + COL_SUP_NOTES + " TEXT, "
                + COL_SUP_CREATED_AT + " INTEGER DEFAULT 0"
                + ");");

        // 2. Extend Products safely (idempotent ALTER TABLE for upgrades & fresh installs)
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_BARCODE, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_SKU, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_BRAND, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_UNIT, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_STOCK_QTY, "INTEGER DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_MIN_STOCK_ALERT, "INTEGER DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_SUPPLIER_ID, "INTEGER");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_WHOLESALE_PRICE, "REAL DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_INSTALLMENT_PRICE, "REAL DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_MIN_SELL_PRICE, "REAL DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_TVA_RATE, "REAL DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_DEFAULT_DISCOUNT, "REAL DEFAULT 0");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_STORAGE_LOCATION, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_EXPIRY_DATE, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_LOT_NUMBER, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_ORIGIN_COUNTRY, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_MATERIAL, "TEXT");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_AVAILABLE_IN_POS, "INTEGER DEFAULT 1");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_RETURNABLE, "INTEGER DEFAULT 1");
        safeAddColumn(db, TABLE_PRODUCTS, COL_PROD_EXPIRY_ALERT_ENABLED, "INTEGER DEFAULT 0");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_barcode ON " + TABLE_PRODUCTS + "(" + COL_PROD_BARCODE + ");");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_supplier ON " + TABLE_PRODUCTS + "(" + COL_PROD_SUPPLIER_ID + ");");

        // 3. Supplier Transactions
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SUPPLIER_TRANSACTIONS + " ("
                + COL_ST_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_ST_SUPPLIER_ID + " INTEGER NOT NULL, "
                + COL_ST_TYPE + " TEXT NOT NULL, "
                + COL_ST_AMOUNT + " REAL DEFAULT 0, "
                + COL_ST_PAYMENT_METHOD + " TEXT DEFAULT 'CASH', "
                + COL_ST_DATE + " TEXT, "
                + COL_ST_MILLIS + " INTEGER DEFAULT 0, "
                + COL_ST_NOTE + " TEXT, "
                + COL_ST_RECEIPT_PATH + " TEXT, "
                + COL_ST_RUNNING_BALANCE + " REAL DEFAULT 0, "
                + COL_ST_CREATED_AT + " INTEGER DEFAULT 0, "
                + "FOREIGN KEY (" + COL_ST_SUPPLIER_ID + ") REFERENCES "
                + TABLE_SUPPLIERS + "(" + COL_SUP_ID + ") ON DELETE CASCADE"
                + ");");

        // 4. Stock Movements
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_STOCK_MOVEMENTS + " ("
                + COL_SM_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SM_PRODUCT_ID + " INTEGER NOT NULL, "
                + COL_SM_DELTA_QTY + " INTEGER NOT NULL, "
                + COL_SM_REASON + " TEXT NOT NULL, "
                + COL_SM_REFERENCE_ID + " INTEGER DEFAULT 0, "
                + COL_SM_NOTE + " TEXT, "
                + COL_SM_CREATED_AT + " INTEGER DEFAULT 0, "
                + "FOREIGN KEY (" + COL_SM_PRODUCT_ID + ") REFERENCES "
                + TABLE_PRODUCTS + "(" + COL_PROD_ID + ") ON DELETE CASCADE"
                + ");");

        // 5. Sales Invoices (Distinct from TABLE_INVOICES purchase receipts)
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SALES_INVOICES + " ("
                + COL_SI_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SI_NUMBER + " TEXT NOT NULL UNIQUE, "
                + COL_SI_CUSTOMER_NAME + " TEXT, "
                + COL_SI_CUSTOMER_PHONE + " TEXT, "
                + COL_SI_CUSTOMER_CODE + " TEXT, "
                + COL_SI_CUSTOMER_ICE + " TEXT, "
                + COL_SI_CUSTOMER_ADDRESS + " TEXT, "
                + COL_SI_STATUS + " TEXT DEFAULT 'PAID', "
                + COL_SI_PAYMENT_METHOD + " TEXT DEFAULT 'نقداً', "
                + COL_SI_PRICING_MODE + " TEXT DEFAULT 'STANDARD', "
                + COL_SI_SUBTOTAL_ORIGINAL + " REAL DEFAULT 0, "
                + COL_SI_DISCOUNT_TYPE + " TEXT DEFAULT 'FIXED', "
                + COL_SI_DISCOUNT_VALUE + " REAL DEFAULT 0, "
                + COL_SI_DISCOUNT_AMOUNT + " REAL DEFAULT 0, "
                + COL_SI_DISCOUNT_SCOPE + " TEXT DEFAULT 'ALL', "
                + COL_SI_TAX_RATE + " REAL DEFAULT 0, "
                + COL_SI_TAX_AMOUNT + " REAL DEFAULT 0, "
                + COL_SI_TOTAL_NET + " REAL DEFAULT 0, "
                + COL_SI_AMOUNT_PAID + " REAL DEFAULT 0, "
                + COL_SI_CREATED_AT_MILLIS + " INTEGER DEFAULT 0, "
                + COL_SI_CREATED_AT_LABEL + " TEXT, "
                + COL_SI_NOTES + " TEXT, "
                + COL_SI_DOC_TYPE + " TEXT DEFAULT 'BON_LIVRAISON', "
                + COL_SI_DELIVERY_DATE + " TEXT, "
                + COL_SI_RELATED_INVOICE_REF + " TEXT, "
                + COL_SI_DELIVERY_LOCATION + " TEXT, "
                + COL_SI_RECEIVER_NAME + " TEXT, "
                + COL_SI_RECEIVER_CONFIRMED + " INTEGER DEFAULT 0"
                + ");");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sales_invoices_created ON "
                + TABLE_SALES_INVOICES + "(" + COL_SI_CREATED_AT_MILLIS + ");");

        // 6. Sales Invoice Items
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SALES_INVOICE_ITEMS + " ("
                + COL_SII_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SII_INVOICE_ID + " INTEGER NOT NULL, "
                + COL_SII_PRODUCT_ID + " INTEGER, "
                + COL_SII_PRODUCT_NAME + " TEXT NOT NULL, "
                + COL_SII_UNIT_PRICE_STD + " REAL DEFAULT 0, "
                + COL_SII_UNIT_PRICE_APP + " REAL DEFAULT 0, "
                + COL_SII_UNIT_COST + " REAL DEFAULT 0, "
                + COL_SII_QTY + " INTEGER DEFAULT 1, "
                + COL_SII_LINE_TOTAL + " REAL DEFAULT 0, "
                + COL_SII_DISCOUNT_ELIGIBLE + " INTEGER DEFAULT 1, "
                + COL_SII_REQUESTED_QTY + " INTEGER DEFAULT 0, "
                + "FOREIGN KEY (" + COL_SII_INVOICE_ID + ") REFERENCES "
                + TABLE_SALES_INVOICES + "(" + COL_SI_ID + ") ON DELETE CASCADE"
                + ");");

        // 7. Invoice Templates (Moroccan A4 FACTURE)
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_INVOICE_TEMPLATES + " ("
                + COL_TPL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TPL_NAME + " TEXT NOT NULL, "
                + COL_TPL_IS_DEFAULT + " INTEGER DEFAULT 0, "
                + COL_TPL_PAPER_SIZE + " TEXT DEFAULT 'A4', "
                + COL_TPL_THEME_PRESET + " TEXT DEFAULT 'NAVY', "
                + COL_TPL_SHOW_LOGO + " INTEGER DEFAULT 1, "
                + COL_TPL_SHOW_STAMP + " INTEGER DEFAULT 0, "
                + COL_TPL_STAMP_PATH + " TEXT, "
                + COL_TPL_STAMP_ROTATION + " REAL DEFAULT -3, "
                + COL_TPL_SHOW_COL_TVA + " INTEGER DEFAULT 0, "
                + COL_TPL_SHOW_COL_REF + " INTEGER DEFAULT 0, "
                + COL_TPL_SHOW_COL_REMISE + " INTEGER DEFAULT 0, "
                + COL_TPL_SHOW_COL_DESC + " INTEGER DEFAULT 1, "
                + COL_TPL_SHOW_RIB + " INTEGER DEFAULT 1, "
                + COL_TPL_BANK_NAME + " TEXT, "
                + COL_TPL_RIB_NUMBER + " TEXT, "
                + COL_TPL_BLOCKS_JSON + " TEXT, "
                + "editor_version INTEGER DEFAULT 1, "
                + COL_TPL_UPDATED_AT + " INTEGER DEFAULT 0"
                + ");");

        seedDefaultInvoiceTemplate(db);
        ensurePerformanceIndexes(db);
    }

    private void safeAddColumn(SQLiteDatabase db, String table, String column, String definition) {
        try {
            db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition + ";");
        } catch (Exception ignored) {
            // Column already exists
        }
    }

    private void seedDefaultInvoiceTemplate(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_INVOICE_TEMPLATES, null);
        boolean empty = true;
        if (c != null) {
            if (c.moveToFirst()) {
                empty = c.getInt(0) == 0;
            }
            c.close();
        }
        if (empty) {
            String approvedJson = FactureDefaultTemplateFactory.createApprovedFacture(
                    PaperConfig.forPreset(PaperConfig.PRESET_A4)).toJsonString();
            ContentValues cv = new ContentValues();
            cv.put(COL_TPL_NAME, "Facture Officielle (TVA)");
            cv.put(COL_TPL_IS_DEFAULT, 1);
            cv.put(COL_TPL_PAPER_SIZE, "A4");
            cv.put(COL_TPL_THEME_PRESET, "NAVY");
            cv.put(COL_TPL_SHOW_LOGO, 1);
            cv.put(COL_TPL_SHOW_STAMP, 0);
            cv.put(COL_TPL_STAMP_PATH, "");
            cv.put(COL_TPL_SHOW_COL_DESC, 1);
            cv.put(COL_TPL_SHOW_RIB, 1);
            cv.put(COL_TPL_BLOCKS_JSON, approvedJson);
            cv.put("editor_version", 1);
            cv.put(COL_TPL_UPDATED_AT, System.currentTimeMillis());
            db.insert(TABLE_INVOICE_TEMPLATES, null, cv);
        }
    }

    private void seedDefaultCategories(SQLiteDatabase db) {
        String[] defaultCategories = {
                "إلكترونيات",
                "ملابس وأزياء",
                "إكسسوارات",
                "مواد غذائية",
                "مستحضرات تجميل",
                "منتجات عامة"
        };
        for (String catName : defaultCategories) {
            ContentValues cv = new ContentValues();
            cv.put(COL_CAT_NAME, catName);
            db.insert(TABLE_CATEGORIES, null, cv);
        }
    }

    // ==========================================
    // CATEGORY OPERATIONS
    // ==========================================

    public long insertCategory(String name) {
        if (name == null || name.trim().isEmpty()) {
            return -1;
        }
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_CAT_NAME, name.trim());
        long id = db.insert(TABLE_CATEGORIES, null, values);
        if (id != -1) {
            logChange("INSERT_CATEGORY", TABLE_CATEGORIES, id, "إضافة قسم: " + name);
        }
        return id;
    }

    public boolean categoryExists(String name, long excludeId) {
        if (name == null) return false;
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT COUNT(*) FROM " + TABLE_CATEGORIES
                + " WHERE LOWER(" + COL_CAT_NAME + ") = LOWER(?) AND " + COL_CAT_ID + " != ?";
        Cursor cursor = db.rawQuery(query, new String[]{name.trim(), String.valueOf(excludeId)});
        boolean exists = false;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                exists = cursor.getInt(0) > 0;
            }
            cursor.close();
        }
        return exists;
    }

    public List<Category> getAllCategories() {
        List<Category> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT " + COL_CAT_ID + ", " + COL_CAT_NAME
                + " FROM " + TABLE_CATEGORIES
                + " ORDER BY " + COL_CAT_NAME + " ASC";

        Cursor cursor = db.rawQuery(query, null);
        if (cursor != null) {
            int idIndex = cursor.getColumnIndex(COL_CAT_ID);
            int nameIndex = cursor.getColumnIndex(COL_CAT_NAME);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idIndex);
                String name = cursor.getString(nameIndex);
                list.add(new Category(id, name));
            }
            cursor.close();
        }
        return list;
    }

    public List<Category> getAllCategoriesWithCount() {
        List<Category> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT c." + COL_CAT_ID + ", c." + COL_CAT_NAME + ", COUNT(p." + COL_PROD_ID + ") AS prod_count "
                + " FROM " + TABLE_CATEGORIES + " c "
                + " LEFT JOIN " + TABLE_PRODUCTS + " p ON c." + COL_CAT_ID + " = p." + COL_PROD_CATEGORY_ID
                + " GROUP BY c." + COL_CAT_ID + ", c." + COL_CAT_NAME
                + " ORDER BY c." + COL_CAT_NAME + " ASC";

        Cursor cursor = db.rawQuery(query, null);
        if (cursor != null) {
            int idIndex = cursor.getColumnIndex(COL_CAT_ID);
            int nameIndex = cursor.getColumnIndex(COL_CAT_NAME);
            int countIndex = cursor.getColumnIndex("prod_count");
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idIndex);
                String name = cursor.getString(nameIndex);
                int count = cursor.getInt(countIndex);
                list.add(new Category(id, name, count));
            }
            cursor.close();
        }
        return list;
    }

    public int getProductCountByCategory(long categoryId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT COUNT(*) FROM " + TABLE_PRODUCTS + " WHERE " + COL_PROD_CATEGORY_ID + " = ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(categoryId)});
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                count = cursor.getInt(0);
            }
            cursor.close();
        }
        return count;
    }

    public boolean updateCategory(long id, String newName) {
        if (newName == null || newName.trim().isEmpty()) {
            return false;
        }
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_CAT_NAME, newName.trim());
        int rows = db.update(TABLE_CATEGORIES, values, COL_CAT_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("UPDATE_CATEGORY", TABLE_CATEGORIES, id, "تعديل قسم: " + newName);
        }
        return rows > 0;
    }

    public boolean deleteCategory(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_CATEGORIES, COL_CAT_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("DELETE_CATEGORY", TABLE_CATEGORIES, id, "حذف قسم ID: " + id);
        }
        return rows > 0;
    }

    // ==========================================
    // PRODUCT OPERATIONS
    // ==========================================

    private ContentValues buildProductContentValues(Product product) {
        ContentValues values = new ContentValues();
        values.put(COL_PROD_NAME, product.getName());
        values.put(COL_PROD_PURCHASE_PRICE, product.getPurchasePrice());
        values.put(COL_PROD_SELLING_PRICE, product.getSellingPrice());
        values.put(COL_PROD_CURRENCY, product.getCurrency());
        values.put(COL_PROD_COLOR, product.getColor());
        values.put(COL_PROD_SIZE, product.getSize());
        values.put(COL_PROD_DESCRIPTION, product.getDescription());
        values.put(COL_PROD_IMAGE_PATH, product.getPrimaryImagePath());
        values.put(COL_PROD_CATEGORY_ID, product.getCategoryId());

        values.put(COL_PROD_LENGTH_VAL, product.getLengthValue());
        values.put(COL_PROD_LENGTH_UNIT, product.getLengthUnit());
        values.put(COL_PROD_WIDTH_VAL, product.getWidthValue());
        values.put(COL_PROD_WIDTH_UNIT, product.getWidthUnit());
        values.put(COL_PROD_HEIGHT_VAL, product.getHeightValue());
        values.put(COL_PROD_HEIGHT_UNIT, product.getHeightUnit());
        values.put(COL_PROD_WEIGHT_VAL, product.getWeightValue());
        values.put(COL_PROD_WEIGHT_UNIT, product.getWeightUnit());
        values.put(COL_PROD_VOLUME_VAL, product.getVolumeValue());
        values.put(COL_PROD_VOLUME_UNIT, product.getVolumeUnit());
        values.put(COL_PROD_IS_FAVORITE, product.isFavorite() ? 1 : 0);

        // Extended v7 fields
        values.put(COL_PROD_BARCODE, product.getBarcode());
        values.put(COL_PROD_SKU, product.getSku());
        values.put(COL_PROD_BRAND, product.getBrand());
        values.put(COL_PROD_UNIT, product.getUnit());
        values.put(COL_PROD_STOCK_QTY, product.getStockQuantity());
        values.put(COL_PROD_MIN_STOCK_ALERT, product.getMinStockAlert());
        if (product.getSupplierId() != null && product.getSupplierId() > 0) {
            values.put(COL_PROD_SUPPLIER_ID, product.getSupplierId());
        } else {
            values.putNull(COL_PROD_SUPPLIER_ID);
        }
        values.put(COL_PROD_WHOLESALE_PRICE, product.getWholesalePrice());
        values.put(COL_PROD_INSTALLMENT_PRICE, product.getInstallmentPrice());
        values.put(COL_PROD_MIN_SELL_PRICE, product.getMinSellPrice());
        values.put(COL_PROD_TVA_RATE, product.getTvaRate());
        values.put(COL_PROD_DEFAULT_DISCOUNT, product.getDefaultDiscount());
        values.put(COL_PROD_STORAGE_LOCATION, product.getStorageLocation());
        values.put(COL_PROD_EXPIRY_DATE, product.getExpiryDate());
        values.put(COL_PROD_LOT_NUMBER, product.getLotNumber());
        values.put(COL_PROD_ORIGIN_COUNTRY, product.getOriginCountry());
        values.put(COL_PROD_MATERIAL, product.getMaterial());
        values.put(COL_PROD_AVAILABLE_IN_POS, product.isAvailableInPos() ? 1 : 0);
        values.put(COL_PROD_RETURNABLE, product.isReturnable() ? 1 : 0);
        values.put(COL_PROD_EXPIRY_ALERT_ENABLED, product.isExpiryAlertEnabled() ? 1 : 0);
        return values;
    }

    public long insertProduct(Product product) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        long insertedId = -1;
        try {
            ContentValues values = buildProductContentValues(product);
            insertedId = db.insert(TABLE_PRODUCTS, null, values);

            // Insert multiple product images
            if (insertedId != -1 && product.getImages() != null) {
                for (ProductImage img : product.getImages()) {
                    ContentValues imgValues = new ContentValues();
                    imgValues.put(COL_IMG_PROD_ID, insertedId);
                    imgValues.put(COL_IMG_PATH, img.getImagePath());
                    imgValues.put(COL_IMG_IS_PRIMARY, img.isPrimary() ? 1 : 0);
                    db.insert(TABLE_PRODUCT_IMAGES, null, imgValues);
                }
            }

            if (insertedId != -1 && product.getStockQuantity() != 0) {
                long now = System.currentTimeMillis();
                ContentValues smValues = new ContentValues();
                smValues.put(COL_SM_PRODUCT_ID, insertedId);
                smValues.put(COL_SM_DELTA_QTY, product.getStockQuantity());
                smValues.put(COL_SM_REASON, StockMovement.REASON_INITIAL);
                smValues.put(COL_SM_REFERENCE_ID, insertedId);
                smValues.put(COL_SM_NOTE, "رصيد افتتاحي");
                smValues.put(COL_SM_CREATED_AT, now);
                db.insert(TABLE_STOCK_MOVEMENTS, null, smValues);

                if (product.getStockQuantity() > 0 && product.getSupplierId() != null && product.getSupplierId() > 0) {
                    SupplierPurchaseDao.insertInitialBatchInTransaction(
                            db, product.getSupplierId(), insertedId,
                            product.getStockQuantity(), product.getPurchasePrice(), now);
                }
            }

            db.setTransactionSuccessful();
            if (insertedId != -1) {
                logChange("INSERT_PRODUCT", TABLE_PRODUCTS, insertedId, "إضافة منتج: " + product.getName());
            }
        } finally {
            db.endTransaction();
        }
        return insertedId;
    }

    public boolean updateProduct(Product product) {
        if (product == null || product.getId() <= 0) return false;
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        boolean success = false;
        try {
            int prevStock = 0;
            Cursor prevCur = db.query(TABLE_PRODUCTS, new String[]{COL_PROD_STOCK_QTY},
                    COL_PROD_ID + " = ?", new String[]{String.valueOf(product.getId())},
                    null, null, null);
            if (prevCur.moveToFirst()) {
                prevStock = prevCur.getInt(0);
            }
            prevCur.close();

            ContentValues values = buildProductContentValues(product);
            int rows = db.update(TABLE_PRODUCTS, values, COL_PROD_ID + " = ?",
                    new String[]{String.valueOf(product.getId())});

            if (rows > 0) {
                if (product.getSupplierId() != null && product.getSupplierId() > 0) {
                    long now = System.currentTimeMillis();
                    if (product.getStockQuantity() > prevStock) {
                        SupplierPurchaseDao.insertInitialBatchInTransaction(
                                db, product.getSupplierId(), product.getId(),
                                product.getStockQuantity() - prevStock, product.getPurchasePrice(), now);
                    } else if (product.getStockQuantity() > 0) {
                        Cursor batchCheck = db.rawQuery(
                                "SELECT COUNT(*) FROM " + TABLE_SUPPLIER_PURCHASES
                                        + " WHERE " + COL_SP_PRODUCT_ID + " = ?",
                                new String[]{String.valueOf(product.getId())});
                        boolean hasAnyBatch = batchCheck.moveToFirst() && batchCheck.getInt(0) > 0;
                        batchCheck.close();
                        if (!hasAnyBatch) {
                            SupplierPurchaseDao.insertInitialBatchInTransaction(
                                    db, product.getSupplierId(), product.getId(),
                                    product.getStockQuantity(), product.getPurchasePrice(), now);
                        }
                    }
                }
                db.delete(TABLE_PRODUCT_IMAGES, COL_IMG_PROD_ID + " = ?", new String[]{String.valueOf(product.getId())});
                if (product.getImages() != null) {
                    java.util.Set<String> seenPaths = new java.util.HashSet<>();
                    boolean hasPrimary = false;
                    for (ProductImage img : product.getImages()) {
                        if (img == null || img.getImagePath() == null) continue;
                        String path = img.getImagePath().trim();
                        if (path.isEmpty() || !seenPaths.add(path)) continue;
                        boolean isPrimary = img.isPrimary() && !hasPrimary;
                        if (isPrimary) hasPrimary = true;
                        ContentValues imgValues = new ContentValues();
                        imgValues.put(COL_IMG_PROD_ID, product.getId());
                        imgValues.put(COL_IMG_PATH, path);
                        imgValues.put(COL_IMG_IS_PRIMARY, isPrimary ? 1 : 0);
                        db.insert(TABLE_PRODUCT_IMAGES, null, imgValues);
                    }
                }
                db.setTransactionSuccessful();
                success = true;
                logChange("UPDATE_PRODUCT", TABLE_PRODUCTS, product.getId(), "تعديل منتج: " + product.getName());
            }
        } catch (Exception e) {
            android.util.Log.e("DatabaseHelper", "updateProduct failed for id=" + product.getId(), e);
            success = false;
        } finally {
            db.endTransaction();
        }
        return success;
    }

    /**
     * Deletes product after archiving full details in DeletedProducts table.
     */
    public boolean deleteProduct(long id) {
        Product product = getProductById(id);
        if (product != null) {
            // Archive to deleted products table FIRST
            archiveDeletedProduct(product);
        }

        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_PRODUCT_IMAGES, COL_IMG_PROD_ID + " = ?", new String[]{String.valueOf(id)});
        int rows = db.delete(TABLE_PRODUCTS, COL_PROD_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("DELETE_PRODUCT", TABLE_PRODUCTS, id, "حذف منتج: " + (product != null ? product.getName() : ""));
        }
        return rows > 0;
    }

    /**
     * Atomically deletes multiple products in a single database transaction,
     * archiving each to DeletedProducts table before removal.
     */
    public int bulkDeleteProducts(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) return 0;
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        int count = 0;
        try {
            for (Long id : productIds) {
                Product product = getProductById(id);
                if (product != null) {
                    archiveDeletedProduct(product);
                }
                db.delete(TABLE_PRODUCT_IMAGES, COL_IMG_PROD_ID + " = ?", new String[]{String.valueOf(id)});
                count += db.delete(TABLE_PRODUCTS, COL_PROD_ID + " = ?", new String[]{String.valueOf(id)});
            }
            db.setTransactionSuccessful();
            if (count > 0) {
                logChange("BULK_DELETE_PRODUCTS", TABLE_PRODUCTS, 0, "حذف " + count + " منتجات محددة");
            }
        } finally {
            db.endTransaction();
        }
        return count;
    }

    public Product getProductById(long id) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT p.*, c." + COL_CAT_NAME + " AS category_name "
                + " FROM " + TABLE_PRODUCTS + " p "
                + " LEFT JOIN " + TABLE_CATEGORIES + " c ON p." + COL_PROD_CATEGORY_ID + " = c." + COL_CAT_ID
                + " WHERE p." + COL_PROD_ID + " = ?";

        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(id)});
        Product product = null;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                product = parseProductFromCursor(cursor);
                product.setImages(getImagesForProduct(id));
            }
            cursor.close();
        }
        return product;
    }

    public List<Product> searchProducts(String queryText, long categoryId) {
        return searchProducts(queryText, categoryId, false);
    }

    public List<Product> searchProducts(String queryText, long categoryId, boolean onlyFavorites) {
        List<Product> products = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        StringBuilder sql = new StringBuilder();
        sql.append("SELECT p.*, c.").append(COL_CAT_NAME).append(" AS category_name, ");
        sql.append("s.").append(COL_SUP_NAME).append(" AS supplier_name ");
        sql.append(" FROM ").append(TABLE_PRODUCTS).append(" p ");
        sql.append(" LEFT JOIN ").append(TABLE_CATEGORIES).append(" c ON p.").append(COL_PROD_CATEGORY_ID).append(" = c.").append(COL_CAT_ID);
        sql.append(" LEFT JOIN ").append(TABLE_SUPPLIERS).append(" s ON p.").append(COL_PROD_SUPPLIER_ID).append(" = s.").append(COL_SUP_ID);

        List<String> selectionArgs = new ArrayList<>();
        boolean hasCategory = categoryId > 0;
        boolean hasQuery = queryText != null && !queryText.trim().isEmpty();

        boolean hasCondition = false;
        if (hasCategory || hasQuery || onlyFavorites) {
            sql.append(" WHERE ");
            if (onlyFavorites) {
                sql.append("p.").append(COL_PROD_IS_FAVORITE).append(" = 1");
                hasCondition = true;
            }
            if (hasCategory) {
                if (hasCondition) sql.append(" AND ");
                sql.append("p.").append(COL_PROD_CATEGORY_ID).append(" = ?");
                selectionArgs.add(String.valueOf(categoryId));
                hasCondition = true;
            }
            if (hasQuery) {
                if (hasCondition) sql.append(" AND ");
                sql.append("(p.").append(COL_PROD_NAME).append(" LIKE ? OR c.").append(COL_CAT_NAME)
                        .append(" LIKE ? OR p.").append(COL_PROD_BARCODE).append(" LIKE ? OR p.")
                        .append(COL_PROD_SKU).append(" LIKE ?)");
                String pattern = "%" + queryText.trim() + "%";
                selectionArgs.add(pattern);
                selectionArgs.add(pattern);
                selectionArgs.add(pattern);
                selectionArgs.add(pattern);
            }
        }

        sql.append(" ORDER BY p.").append(COL_PROD_ID).append(" DESC");

        String[] argsArray = selectionArgs.isEmpty() ? null : selectionArgs.toArray(new String[0]);
        Cursor cursor = db.rawQuery(sql.toString(), argsArray);

        if (cursor != null) {
            while (cursor.moveToNext()) {
                Product p = parseProductFromCursor(cursor);
                products.add(p);
            }
            cursor.close();
        }

        return products;
    }

    /**
     * Searches products strictly by name or barcode (excluding description),
     * loading primary image fallback for invoice search suggestions.
     */
    public List<Product> searchProductsByNameOrBarcode(String queryText) {
        List<Product> products = new ArrayList<>();
        if (queryText == null || queryText.trim().isEmpty()) {
            return products;
        }
        SQLiteDatabase db = this.getReadableDatabase();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT p.*, c.").append(COL_CAT_NAME).append(" AS category_name, ");
        sql.append("s.").append(COL_SUP_NAME).append(" AS supplier_name ");
        sql.append(" FROM ").append(TABLE_PRODUCTS).append(" p ");
        sql.append(" LEFT JOIN ").append(TABLE_CATEGORIES).append(" c ON p.").append(COL_PROD_CATEGORY_ID).append(" = c.").append(COL_CAT_ID);
        sql.append(" LEFT JOIN ").append(TABLE_SUPPLIERS).append(" s ON p.").append(COL_PROD_SUPPLIER_ID).append(" = s.").append(COL_SUP_ID);
        sql.append(" WHERE (p.").append(COL_PROD_NAME).append(" LIKE ? OR p.").append(COL_PROD_BARCODE).append(" LIKE ?)");
        sql.append(" ORDER BY p.").append(COL_PROD_ID).append(" DESC LIMIT 12");

        String pattern = "%" + queryText.trim() + "%";
        Cursor cursor = db.rawQuery(sql.toString(), new String[]{pattern, pattern});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                Product p = parseProductFromCursor(cursor);
                if (p.getImagePath() == null || p.getImagePath().trim().isEmpty()) {
                    List<ProductImage> imgs = getImagesForProduct(p.getId());
                    if (!imgs.isEmpty()) {
                        p.setImagePath(imgs.get(0).getImagePath());
                    }
                }
                products.add(p);
            }
            cursor.close();
        }
        return products;
    }

    /**
     * Searches products strictly by product name only (excluding description and barcode).
     */
    public List<Product> searchProductsByNameOnly(String queryText) {
        List<Product> products = new ArrayList<>();
        if (queryText == null || queryText.trim().isEmpty()) {
            return products;
        }
        SQLiteDatabase db = this.getReadableDatabase();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT p.*, c.").append(COL_CAT_NAME).append(" AS category_name, ");
        sql.append("s.").append(COL_SUP_NAME).append(" AS supplier_name ");
        sql.append(" FROM ").append(TABLE_PRODUCTS).append(" p ");
        sql.append(" LEFT JOIN ").append(TABLE_CATEGORIES).append(" c ON p.").append(COL_PROD_CATEGORY_ID).append(" = c.").append(COL_CAT_ID);
        sql.append(" LEFT JOIN ").append(TABLE_SUPPLIERS).append(" s ON p.").append(COL_PROD_SUPPLIER_ID).append(" = s.").append(COL_SUP_ID);
        sql.append(" WHERE p.").append(COL_PROD_NAME).append(" LIKE ?");
        sql.append(" ORDER BY p.").append(COL_PROD_ID).append(" DESC LIMIT 15");

        String pattern = "%" + queryText.trim() + "%";
        Cursor cursor = db.rawQuery(sql.toString(), new String[]{pattern});
        if (cursor != null) {
            while (cursor.moveToNext()) {
                Product p = parseProductFromCursor(cursor);
                if (p.getImagePath() == null || p.getImagePath().trim().isEmpty()) {
                    List<ProductImage> imgs = getImagesForProduct(p.getId());
                    if (!imgs.isEmpty()) {
                        p.setImagePath(imgs.get(0).getImagePath());
                    }
                }
                products.add(p);
            }
            cursor.close();
        }
        return products;
    }

    public boolean setProductFavorite(long productId, boolean isFavorite) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_PROD_IS_FAVORITE, isFavorite ? 1 : 0);
        return db.update(TABLE_PRODUCTS, values, COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)}) > 0;
    }

    public int getTotalProductCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_PRODUCTS, null);
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    public int getTotalCategoryCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_CATEGORIES, null);
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    private Product parseProductFromCursor(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PROD_ID));
        String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_NAME));
        double purchasePrice = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PROD_PURCHASE_PRICE));
        double sellingPrice = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_PROD_SELLING_PRICE));
        String color = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_COLOR));
        String size = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_SIZE));
        String imagePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_IMAGE_PATH));
        long catId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PROD_CATEGORY_ID));
        String catName = cursor.getString(cursor.getColumnIndexOrThrow("category_name"));

        Product product = new Product(id, name, purchasePrice, sellingPrice, color, size, imagePath, catId, catName);

        int lenValIdx = cursor.getColumnIndex(COL_PROD_LENGTH_VAL);
        if (lenValIdx != -1 && !cursor.isNull(lenValIdx)) {
            product.setLengthValue(cursor.getDouble(lenValIdx));
            product.setLengthUnit(cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_LENGTH_UNIT)));
        }

        int widthValIdx = cursor.getColumnIndex(COL_PROD_WIDTH_VAL);
        if (widthValIdx != -1 && !cursor.isNull(widthValIdx)) {
            product.setWidthValue(cursor.getDouble(widthValIdx));
            product.setWidthUnit(cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_WIDTH_UNIT)));
        }

        int heightValIdx = cursor.getColumnIndex(COL_PROD_HEIGHT_VAL);
        if (heightValIdx != -1 && !cursor.isNull(heightValIdx)) {
            product.setHeightValue(cursor.getDouble(heightValIdx));
            product.setHeightUnit(cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_HEIGHT_UNIT)));
        }

        int weightValIdx = cursor.getColumnIndex(COL_PROD_WEIGHT_VAL);
        if (weightValIdx != -1 && !cursor.isNull(weightValIdx)) {
            product.setWeightValue(cursor.getDouble(weightValIdx));
            product.setWeightUnit(cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_WEIGHT_UNIT)));
        }

        int volValIdx = cursor.getColumnIndex(COL_PROD_VOLUME_VAL);
        if (volValIdx != -1 && !cursor.isNull(volValIdx)) {
            product.setVolumeValue(cursor.getDouble(volValIdx));
            product.setVolumeUnit(cursor.getString(cursor.getColumnIndexOrThrow(COL_PROD_VOLUME_UNIT)));
        }

        int currIdx = cursor.getColumnIndex(COL_PROD_CURRENCY);
        if (currIdx != -1 && !cursor.isNull(currIdx)) {
            product.setCurrency(cursor.getString(currIdx));
        }

        int descIdx = cursor.getColumnIndex(COL_PROD_DESCRIPTION);
        if (descIdx != -1 && !cursor.isNull(descIdx)) {
            product.setDescription(cursor.getString(descIdx));
        }

        int favIdx = cursor.getColumnIndex(COL_PROD_IS_FAVORITE);
        if (favIdx != -1 && !cursor.isNull(favIdx)) {
            product.setFavorite(cursor.getInt(favIdx) == 1);
        }

        // Extended v7 columns
        product.setBarcode(getStringOrEmpty(cursor, COL_PROD_BARCODE));
        product.setSku(getStringOrEmpty(cursor, COL_PROD_SKU));
        product.setBrand(getStringOrEmpty(cursor, COL_PROD_BRAND));
        product.setUnit(getStringOrEmpty(cursor, COL_PROD_UNIT));
        product.setStockQuantity(getIntOrDefault(cursor, COL_PROD_STOCK_QTY, 0));
        product.setMinStockAlert(getIntOrDefault(cursor, COL_PROD_MIN_STOCK_ALERT, 0));

        int supIdx = cursor.getColumnIndex(COL_PROD_SUPPLIER_ID);
        if (supIdx != -1 && !cursor.isNull(supIdx)) {
            long supId = cursor.getLong(supIdx);
            if (supId > 0) product.setSupplierId(supId);
        }
        String supName = getStringOrEmpty(cursor, "supplier_name");
        if (!supName.isEmpty()) product.setSupplierName(supName);

        product.setWholesalePrice(getDoubleOrDefault(cursor, COL_PROD_WHOLESALE_PRICE, 0));
        product.setInstallmentPrice(getDoubleOrDefault(cursor, COL_PROD_INSTALLMENT_PRICE, 0));
        product.setMinSellPrice(getDoubleOrDefault(cursor, COL_PROD_MIN_SELL_PRICE, 0));
        product.setTvaRate(getDoubleOrDefault(cursor, COL_PROD_TVA_RATE, 0));
        product.setDefaultDiscount(getDoubleOrDefault(cursor, COL_PROD_DEFAULT_DISCOUNT, 0));
        product.setStorageLocation(getStringOrEmpty(cursor, COL_PROD_STORAGE_LOCATION));
        product.setExpiryDate(getStringOrEmpty(cursor, COL_PROD_EXPIRY_DATE));
        product.setLotNumber(getStringOrEmpty(cursor, COL_PROD_LOT_NUMBER));
        product.setOriginCountry(getStringOrEmpty(cursor, COL_PROD_ORIGIN_COUNTRY));
        product.setMaterial(getStringOrEmpty(cursor, COL_PROD_MATERIAL));
        product.setAvailableInPos(getIntOrDefault(cursor, COL_PROD_AVAILABLE_IN_POS, 1) == 1);
        product.setReturnable(getIntOrDefault(cursor, COL_PROD_RETURNABLE, 1) == 1);
        product.setExpiryAlertEnabled(getIntOrDefault(cursor, COL_PROD_EXPIRY_ALERT_ENABLED, 0) == 1);

        return product;
    }

    private static String getStringOrEmpty(Cursor c, String col) {
        int idx = c.getColumnIndex(col);
        return (idx != -1 && !c.isNull(idx)) ? c.getString(idx) : "";
    }

    private static int getIntOrDefault(Cursor c, String col, int def) {
        int idx = c.getColumnIndex(col);
        return (idx != -1 && !c.isNull(idx)) ? c.getInt(idx) : def;
    }

    private static double getDoubleOrDefault(Cursor c, String col, double def) {
        int idx = c.getColumnIndex(col);
        return (idx != -1 && !c.isNull(idx)) ? c.getDouble(idx) : def;
    }

    public Product getProductByBarcode(String barcode) {
        if (barcode == null || barcode.trim().isEmpty()) return null;
        SQLiteDatabase db = this.getReadableDatabase();
        String sql = "SELECT p.*, c." + COL_CAT_NAME + " AS category_name "
                + "FROM " + TABLE_PRODUCTS + " p "
                + "LEFT JOIN " + TABLE_CATEGORIES + " c ON p." + COL_PROD_CATEGORY_ID + " = c." + COL_CAT_ID
                + " WHERE p." + COL_PROD_BARCODE + " = ? OR p." + COL_PROD_SKU + " = ? LIMIT 1";
        Cursor cursor = db.rawQuery(sql, new String[]{barcode.trim(), barcode.trim()});
        Product product = null;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                product = parseProductFromCursor(cursor);
            }
            cursor.close();
        }
        return product;
    }

    public boolean adjustStock(long productId, int deltaQty, String reason, long referenceId, String note) {
        if (productId <= 0 || deltaQty == 0) return false;
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        boolean updated = false;
        try {
            int currentQty = 0;
            Cursor c = db.query(TABLE_PRODUCTS, new String[]{COL_PROD_STOCK_QTY},
                    COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)}, null, null, null);
            if (c != null) {
                if (c.moveToFirst() && !c.isNull(0)) {
                    currentQty = c.getInt(0);
                }
                c.close();
            } else {
                return false;
            }

            int nextQty = Math.max(0, currentQty + deltaQty);
            ContentValues prodCv = new ContentValues();
            prodCv.put(COL_PROD_STOCK_QTY, nextQty);
            int rows = db.update(TABLE_PRODUCTS, prodCv, COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)});

            if (rows > 0) {
                ContentValues smCv = new ContentValues();
                smCv.put(COL_SM_PRODUCT_ID, productId);
                smCv.put(COL_SM_DELTA_QTY, deltaQty);
                smCv.put(COL_SM_REASON, reason != null ? reason : StockMovement.REASON_ADJUSTMENT);
                smCv.put(COL_SM_REFERENCE_ID, referenceId);
                smCv.put(COL_SM_NOTE, note != null ? note : "");
                smCv.put(COL_SM_CREATED_AT, System.currentTimeMillis());
                db.insert(TABLE_STOCK_MOVEMENTS, null, smCv);
                db.setTransactionSuccessful();
                updated = true;
            }
        } finally {
            db.endTransaction();
        }
        return updated;
    }

    public List<StockMovement> getStockMovementsForProduct(long productId) {
        List<StockMovement> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor c = db.query(TABLE_STOCK_MOVEMENTS, null,
                COL_SM_PRODUCT_ID + " = ?", new String[]{String.valueOf(productId)},
                null, null, COL_SM_CREATED_AT + " DESC, " + COL_SM_ID + " DESC");
        if (c != null) {
            while (c.moveToNext()) {
                StockMovement m = new StockMovement();
                m.setId(c.getLong(c.getColumnIndexOrThrow(COL_SM_ID)));
                m.setProductId(c.getLong(c.getColumnIndexOrThrow(COL_SM_PRODUCT_ID)));
                m.setDeltaQty(c.getInt(c.getColumnIndexOrThrow(COL_SM_DELTA_QTY)));
                m.setReason(c.getString(c.getColumnIndexOrThrow(COL_SM_REASON)));
                m.setReferenceId(c.getLong(c.getColumnIndexOrThrow(COL_SM_REFERENCE_ID)));
                m.setNote(c.getString(c.getColumnIndexOrThrow(COL_SM_NOTE)));
                m.setCreatedAt(c.getLong(c.getColumnIndexOrThrow(COL_SM_CREATED_AT)));
                list.add(m);
            }
            c.close();
        }
        return list;
    }

    // ==========================================
    // PRODUCT IMAGES OPERATIONS
    // ==========================================

    public List<ProductImage> getImagesForProduct(long productId) {
        List<ProductImage> images = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_PRODUCT_IMAGES, null,
                COL_IMG_PROD_ID + " = ?", new String[]{String.valueOf(productId)},
                null, null, COL_IMG_IS_PRIMARY + " DESC, " + COL_IMG_ID + " ASC");

        if (cursor != null) {
            int idIdx = cursor.getColumnIndex(COL_IMG_ID);
            int pathIdx = cursor.getColumnIndex(COL_IMG_PATH);
            int primaryIdx = cursor.getColumnIndex(COL_IMG_IS_PRIMARY);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idIdx);
                String path = cursor.getString(pathIdx);
                boolean isPrimary = cursor.getInt(primaryIdx) == 1;
                images.add(new ProductImage(id, productId, path, isPrimary));
            }
            cursor.close();
        }
        return images;
    }

    public boolean setPrimaryImage(long productId, long imageId) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        boolean success = false;
        try {
            ContentValues resetValues = new ContentValues();
            resetValues.put(COL_IMG_IS_PRIMARY, 0);
            db.update(TABLE_PRODUCT_IMAGES, resetValues, COL_IMG_PROD_ID + " = ?", new String[]{String.valueOf(productId)});

            ContentValues setValues = new ContentValues();
            setValues.put(COL_IMG_IS_PRIMARY, 1);
            db.update(TABLE_PRODUCT_IMAGES, setValues, COL_IMG_ID + " = ?", new String[]{String.valueOf(imageId)});

            // Also update product's main image_path column
            Cursor cursor = db.query(TABLE_PRODUCT_IMAGES, new String[]{COL_IMG_PATH},
                    COL_IMG_ID + " = ?", new String[]{String.valueOf(imageId)}, null, null, null);
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    String path = cursor.getString(0);
                    ContentValues prodValues = new ContentValues();
                    prodValues.put(COL_PROD_IMAGE_PATH, path);
                    db.update(TABLE_PRODUCTS, prodValues, COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)});
                }
                cursor.close();
            }

            db.setTransactionSuccessful();
            success = true;
        } finally {
            db.endTransaction();
        }
        return success;
    }

    public long insertProductImage(long productId, String imagePath, boolean isPrimary) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues imgValues = new ContentValues();
        imgValues.put(COL_IMG_PROD_ID, productId);
        imgValues.put(COL_IMG_PATH, imagePath);
        imgValues.put(COL_IMG_IS_PRIMARY, isPrimary ? 1 : 0);
        return db.insert(TABLE_PRODUCT_IMAGES, null, imgValues);
    }

    public List<ProductImage> getProductImages(long productId) {
        return getImagesForProduct(productId);
    }

    public boolean deleteSingleProductImage(long imageId) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_PRODUCT_IMAGES, COL_IMG_ID + " = ?", new String[]{String.valueOf(imageId)});
        return rows > 0;
    }

    public List<ProductImage> getAllProductImages() {
        List<ProductImage> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_PRODUCT_IMAGES, null, null, null, null, null, null);
        if (cursor != null) {
            int idIdx = cursor.getColumnIndex(COL_IMG_ID);
            int prodIdIdx = cursor.getColumnIndex(COL_IMG_PROD_ID);
            int pathIdx = cursor.getColumnIndex(COL_IMG_PATH);
            int primaryIdx = cursor.getColumnIndex(COL_IMG_IS_PRIMARY);
            while (cursor.moveToNext()) {
                list.add(new ProductImage(
                        cursor.getLong(idIdx),
                        cursor.getLong(prodIdIdx),
                        cursor.getString(pathIdx),
                        cursor.getInt(primaryIdx) == 1
                ));
            }
            cursor.close();
        }
        return list;
    }

    public int getAllProductImagesCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_PRODUCT_IMAGES, null);
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    public void updateProductImageRecordPath(long imageId, String newPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_IMG_PATH, newPath);
        db.update(TABLE_PRODUCT_IMAGES, cv, COL_IMG_ID + " = ?", new String[]{String.valueOf(imageId)});
    }

    public void updateProductPrimaryImagePath(long productId, String newPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_PROD_IMAGE_PATH, newPath);
        db.update(TABLE_PRODUCTS, cv, COL_PROD_ID + " = ?", new String[]{String.valueOf(productId)});
    }

    public void updateDeletedProductImagePath(long deletedId, String newPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_DEL_IMAGE_PATH, newPath);
        db.update(TABLE_DELETED_PRODUCTS, cv, COL_DEL_ID + " = ?", new String[]{String.valueOf(deletedId)});
    }

    // ==========================================
    // DELETED PRODUCTS ARCHIVE & RECOVERY
    // ==========================================

    public void archiveDeletedProduct(Product product) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_DEL_ORIGINAL_ID, product.getId());
        values.put(COL_DEL_NAME, product.getName());
        values.put(COL_DEL_PURCHASE_PRICE, product.getPurchasePrice());
        values.put(COL_DEL_SELLING_PRICE, product.getSellingPrice());
        values.put(COL_DEL_COLOR, product.getColor());
        values.put(COL_DEL_SIZE, product.getSize());
        values.put(COL_DEL_IMAGE_PATH, product.getPrimaryImagePath());
        values.put(COL_DEL_CATEGORY_NAME, product.getCategoryName());

        try {
            JSONObject measJson = new JSONObject();
            measJson.put("length_val", product.getLengthValue());
            measJson.put("length_unit", product.getLengthUnit());
            measJson.put("width_val", product.getWidthValue());
            measJson.put("width_unit", product.getWidthUnit());
            measJson.put("height_val", product.getHeightValue());
            measJson.put("height_unit", product.getHeightUnit());
            measJson.put("weight_val", product.getWeightValue());
            measJson.put("weight_unit", product.getWeightUnit());
            measJson.put("volume_val", product.getVolumeValue());
            measJson.put("volume_unit", product.getVolumeUnit());
            values.put(COL_DEL_MEASUREMENTS_JSON, measJson.toString());

            JSONArray imgArray = new JSONArray();
            List<ProductImage> images = getImagesForProduct(product.getId());
            for (ProductImage img : images) {
                JSONObject imgObj = new JSONObject();
                imgObj.put("path", img.getImagePath());
                imgObj.put("is_primary", img.isPrimary());
                imgArray.put(imgObj);
            }
            values.put(COL_DEL_IMAGES_JSON, imgArray.toString());
        } catch (Exception ignored) {
        }

        db.insert(TABLE_DELETED_PRODUCTS, null, values);
    }

    public List<DeletedProduct> getAllDeletedProducts() {
        List<DeletedProduct> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_DELETED_PRODUCTS, null, null, null, null, null, COL_DEL_ID + " DESC");

        if (cursor != null) {
            int idIdx = cursor.getColumnIndex(COL_DEL_ID);
            int origIdIdx = cursor.getColumnIndex(COL_DEL_ORIGINAL_ID);
            int nameIdx = cursor.getColumnIndex(COL_DEL_NAME);
            int purchaseIdx = cursor.getColumnIndex(COL_DEL_PURCHASE_PRICE);
            int sellingIdx = cursor.getColumnIndex(COL_DEL_SELLING_PRICE);
            int colorIdx = cursor.getColumnIndex(COL_DEL_COLOR);
            int sizeIdx = cursor.getColumnIndex(COL_DEL_SIZE);
            int imgIdx = cursor.getColumnIndex(COL_DEL_IMAGE_PATH);
            int catIdx = cursor.getColumnIndex(COL_DEL_CATEGORY_NAME);
            int measIdx = cursor.getColumnIndex(COL_DEL_MEASUREMENTS_JSON);
            int imgsIdx = cursor.getColumnIndex(COL_DEL_IMAGES_JSON);
            int dateIdx = cursor.getColumnIndex(COL_DEL_DELETED_AT);

            while (cursor.moveToNext()) {
                DeletedProduct dp = new DeletedProduct();
                dp.setId(cursor.getLong(idIdx));
                dp.setOriginalProductId(cursor.getLong(origIdIdx));
                dp.setName(cursor.getString(nameIdx));
                dp.setPurchasePrice(cursor.getDouble(purchaseIdx));
                dp.setSellingPrice(cursor.getDouble(sellingIdx));
                dp.setColor(cursor.getString(colorIdx));
                dp.setSize(cursor.getString(sizeIdx));
                dp.setImagePath(cursor.getString(imgIdx));
                dp.setCategoryName(cursor.getString(catIdx));
                dp.setMeasurementsJson(cursor.getString(measIdx));
                dp.setImagesJson(cursor.getString(imgsIdx));
                dp.setDeletedAt(cursor.getString(dateIdx));
                list.add(dp);
            }
            cursor.close();
        }
        return list;
    }

    public boolean restoreDeletedProduct(long deletedRecordId) {
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.query(TABLE_DELETED_PRODUCTS, null, COL_DEL_ID + " = ?",
                new String[]{String.valueOf(deletedRecordId)}, null, null, null);

        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            return false;
        }

        String name = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_NAME));
        double purchase = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_DEL_PURCHASE_PRICE));
        double selling = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_DEL_SELLING_PRICE));
        String color = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_COLOR));
        String size = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_SIZE));
        String imgPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_IMAGE_PATH));
        String catName = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_CATEGORY_NAME));
        String measJsonStr = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_MEASUREMENTS_JSON));
        String imagesJsonStr = cursor.getString(cursor.getColumnIndexOrThrow(COL_DEL_IMAGES_JSON));
        cursor.close();

        // Find or create category
        long catId = 1;
        if (catName != null && !catName.isEmpty()) {
            Cursor catCursor = db.query(TABLE_CATEGORIES, new String[]{COL_CAT_ID},
                    COL_CAT_NAME + " = ?", new String[]{catName}, null, null, null);
            if (catCursor != null && catCursor.moveToFirst()) {
                catId = catCursor.getLong(0);
                catCursor.close();
            } else {
                if (catCursor != null) catCursor.close();
                ContentValues cv = new ContentValues();
                cv.put(COL_CAT_NAME, catName);
                catId = db.insert(TABLE_CATEGORIES, null, cv);
            }
        }

        Product restored = new Product(0, name, purchase, selling, color, size, imgPath, catId, catName);

        try {
            if (measJsonStr != null && !measJsonStr.isEmpty()) {
                JSONObject obj = new JSONObject(measJsonStr);
                restored.setLengthValue(obj.optDouble("length_val", 0));
                restored.setLengthUnit(obj.optString("length_unit", null));
                restored.setWidthValue(obj.optDouble("width_val", 0));
                restored.setWidthUnit(obj.optString("width_unit", null));
                restored.setHeightValue(obj.optDouble("height_val", 0));
                restored.setHeightUnit(obj.optString("height_unit", null));
                restored.setWeightValue(obj.optDouble("weight_val", 0));
                restored.setWeightUnit(obj.optString("weight_unit", null));
                restored.setVolumeValue(obj.optDouble("volume_val", 0));
                restored.setVolumeUnit(obj.optString("volume_unit", null));
            }

            if (imagesJsonStr != null && !imagesJsonStr.isEmpty()) {
                JSONArray arr = new JSONArray(imagesJsonStr);
                List<ProductImage> imgs = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject io = arr.getJSONObject(i);
                    imgs.add(new ProductImage(0, io.getString("path"), io.optBoolean("is_primary", false)));
                }
                restored.setImages(imgs);
            }
        } catch (Exception ignored) {
        }

        long newProdId = insertProduct(restored);
        if (newProdId != -1) {
            db.delete(TABLE_DELETED_PRODUCTS, COL_DEL_ID + " = ?", new String[]{String.valueOf(deletedRecordId)});
            logChange("RESTORE_PRODUCT", TABLE_PRODUCTS, newProdId, "استرجاع منتج: " + name);
            return true;
        }
        return false;
    }

    // ==========================================
    // BACKUP HISTORY OPERATIONS
    // ==========================================

    public long insertBackupRecord(BackupRecord record) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_BK_NAME, record.getBackupName());
        cv.put(COL_BK_TYPE, record.getBackupType());
        cv.put(COL_BK_FILE_PATH, record.getFilePath());
        cv.put(COL_BK_FILE_SIZE, record.getFileSize());
        cv.put(COL_BK_PROD_COUNT, record.getProductCount());
        cv.put(COL_BK_CAT_COUNT, record.getCategoryCount());
        cv.put(COL_BK_DRIVE_FILE_ID, record.getDriveFileId());
        cv.put(COL_BK_IS_CLOUD, record.isCloud() ? 1 : 0);

        return db.insert(TABLE_BACKUP_HISTORY, null, cv);
    }

    public List<BackupRecord> getAllBackupRecords() {
        List<BackupRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_BACKUP_HISTORY, null, null, null, null, null, COL_BK_ID + " DESC");

        if (cursor != null) {
            int idIdx = cursor.getColumnIndex(COL_BK_ID);
            int nameIdx = cursor.getColumnIndex(COL_BK_NAME);
            int typeIdx = cursor.getColumnIndex(COL_BK_TYPE);
            int pathIdx = cursor.getColumnIndex(COL_BK_FILE_PATH);
            int sizeIdx = cursor.getColumnIndex(COL_BK_FILE_SIZE);
            int prodIdx = cursor.getColumnIndex(COL_BK_PROD_COUNT);
            int catIdx = cursor.getColumnIndex(COL_BK_CAT_COUNT);
            int dateIdx = cursor.getColumnIndex(COL_BK_CREATED_AT);
            int driveIdx = cursor.getColumnIndex(COL_BK_DRIVE_FILE_ID);
            int cloudIdx = cursor.getColumnIndex(COL_BK_IS_CLOUD);

            while (cursor.moveToNext()) {
                BackupRecord br = new BackupRecord();
                br.setId(cursor.getLong(idIdx));
                br.setBackupName(cursor.getString(nameIdx));
                br.setBackupType(cursor.getString(typeIdx));
                br.setFilePath(cursor.getString(pathIdx));
                br.setFileSize(cursor.getLong(sizeIdx));
                br.setProductCount(cursor.getInt(prodIdx));
                br.setCategoryCount(cursor.getInt(catIdx));
                br.setCreatedAt(cursor.getString(dateIdx));
                br.setDriveFileId(cursor.getString(driveIdx));
                br.setCloud(cursor.getInt(cloudIdx) == 1);
                list.add(br);
            }
            cursor.close();
        }
        return list;
    }

    public boolean deleteBackupRecord(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_BACKUP_HISTORY, COL_BK_ID + " = ?", new String[]{String.valueOf(id)});
        return rows > 0;
    }

    // ==========================================
    // CHANGE LOG OPERATIONS
    // ==========================================

    public void logChange(String actionType, String tableName, long recordId, String description) {
        try {
            SQLiteDatabase db = this.getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put(COL_LOG_ACTION, actionType);
            cv.put(COL_LOG_TABLE, tableName);
            cv.put(COL_LOG_RECORD_ID, recordId);
            cv.put(COL_LOG_DESC, description);
            cv.put(COL_LOG_IS_SYNCED, 0);
            db.insert(TABLE_CHANGE_LOG, null, cv);

            if (appContext != null
                    && !TABLE_PRODUCTS.equals(tableName)
                    && !TABLE_CATEGORIES.equals(tableName)
                    && !TABLE_BACKUP_HISTORY.equals(tableName)
                    && !TABLE_CHANGE_LOG.equals(tableName)) {
                com.client.mystore.utils.BackupManager.onBusinessDataChanged(appContext, actionType);
            }
        } catch (Exception ignored) {
        }
    }

    public int getUnsyncedChangesCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_CHANGE_LOG + " WHERE " + COL_LOG_IS_SYNCED + " = 0", null);
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    public void markAllChangesSynced() {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_LOG_IS_SYNCED, 1);
        db.update(TABLE_CHANGE_LOG, cv, null, null);
    }

    // ==========================================
    // CREDIT & INVOICE OPERATIONS
    // ==========================================

    public long insertCredit(CreditRecord credit) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CREDIT_TYPE, credit.getType());
        cv.put(COL_CREDIT_TITLE, credit.getTitle());
        cv.put(COL_CREDIT_PERSON, credit.getPersonName());
        cv.put(COL_CREDIT_AMOUNT, credit.getAmount());
        cv.put(COL_CREDIT_CURRENCY, credit.getCurrency());
        cv.put(COL_CREDIT_DATE, credit.getCreditDate());
        cv.put(COL_CREDIT_DUE_DATE, credit.getDueDate());
        cv.put(COL_CREDIT_DUE_MILLIS, credit.getDueDateMillis());
        cv.put(COL_CREDIT_IMAGE_PATH, credit.getInvoiceImagePath());
        cv.put(COL_CREDIT_IS_PAID, credit.isPaid() ? 1 : 0);
        cv.put(COL_CREDIT_NOTES, credit.getNotes());
        cv.put(COL_CREDIT_IS_FAVORITE, credit.isFavorite() ? 1 : 0);

        long id = db.insert(TABLE_CREDITS, null, cv);
        if (id != -1) {
            logChange("INSERT_CREDIT", TABLE_CREDITS, id, "إضافة كريدي: " + credit.getPersonName());
        }
        return id;
    }

    public boolean updateCredit(CreditRecord credit) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CREDIT_TYPE, credit.getType());
        cv.put(COL_CREDIT_TITLE, credit.getTitle());
        cv.put(COL_CREDIT_PERSON, credit.getPersonName());
        cv.put(COL_CREDIT_AMOUNT, credit.getAmount());
        cv.put(COL_CREDIT_CURRENCY, credit.getCurrency());
        cv.put(COL_CREDIT_DATE, credit.getCreditDate());
        cv.put(COL_CREDIT_DUE_DATE, credit.getDueDate());
        cv.put(COL_CREDIT_DUE_MILLIS, credit.getDueDateMillis());
        cv.put(COL_CREDIT_IMAGE_PATH, credit.getInvoiceImagePath());
        cv.put(COL_CREDIT_IS_PAID, credit.isPaid() ? 1 : 0);
        cv.put(COL_CREDIT_NOTES, credit.getNotes());
        cv.put(COL_CREDIT_IS_FAVORITE, credit.isFavorite() ? 1 : 0);

        int rows = db.update(TABLE_CREDITS, cv, COL_CREDIT_ID + " = ?", new String[]{String.valueOf(credit.getId())});
        if (rows > 0) {
            logChange("UPDATE_CREDIT", TABLE_CREDITS, credit.getId(), "تعديل كريدي: " + credit.getPersonName());
        }
        return rows > 0;
    }

    public boolean deleteCredit(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_CREDITS, COL_CREDIT_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("DELETE_CREDIT", TABLE_CREDITS, id, "حذف كريدي ID: " + id);
        }
        return rows > 0;
    }

    public boolean setCreditPaid(long id, boolean isPaid) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CREDIT_IS_PAID, isPaid ? 1 : 0);
        int rows = db.update(TABLE_CREDITS, cv, COL_CREDIT_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("SET_CREDIT_PAID", TABLE_CREDITS, id, "تحديث حالة السداد ID: " + id);
        }
        return rows > 0;
    }

    public boolean setCreditFavorite(long creditId, boolean isFavorite) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CREDIT_IS_FAVORITE, isFavorite ? 1 : 0);
        return db.update(TABLE_CREDITS, cv, COL_CREDIT_ID + " = ?", new String[]{String.valueOf(creditId)}) > 0;
    }

    public CreditRecord getCreditById(long id) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_CREDITS, null, COL_CREDIT_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null);
        CreditRecord record = null;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                record = parseCreditFromCursor(cursor);
            }
            cursor.close();
        }
        return record;
    }

    public List<CreditRecord> getAllCredits() {
        return getAllCredits(false);
    }

    public List<CreditRecord> getAllCredits(boolean onlyFavorites) {
        List<CreditRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = onlyFavorites ? COL_CREDIT_IS_FAVORITE + " = 1" : null;
        Cursor cursor = db.query(TABLE_CREDITS, null, selection, null, null, null,
                COL_CREDIT_IS_PAID + " ASC, " + COL_CREDIT_ID + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(parseCreditFromCursor(cursor));
            }
            cursor.close();
        }
        return list;
    }

    public List<CreditRecord> getCreditsByType(String type) {
        return getCreditsByType(type, false);
    }

    public List<CreditRecord> getCreditsByType(String type, boolean onlyFavorites) {
        List<CreditRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = COL_CREDIT_TYPE + " = ?" + (onlyFavorites ? " AND " + COL_CREDIT_IS_FAVORITE + " = 1" : "");
        Cursor cursor = db.query(TABLE_CREDITS, null, selection,
                new String[]{type}, null, null, COL_CREDIT_IS_PAID + " ASC, " + COL_CREDIT_ID + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(parseCreditFromCursor(cursor));
            }
            cursor.close();
        }
        return list;
    }

    public List<CreditRecord> getCreditsWithInvoices() {
        List<CreditRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_CREDITS, null,
                COL_CREDIT_IMAGE_PATH + " IS NOT NULL AND " + COL_CREDIT_IMAGE_PATH + " != ''",
                null, null, null, COL_CREDIT_ID + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(parseCreditFromCursor(cursor));
            }
            cursor.close();
        }
        return list;
    }

    public List<CreditRecord> getPendingDueReminders() {
        return getPendingDueReminders(false);
    }

    public List<CreditRecord> getPendingDueReminders(boolean onlyFavorites) {
        List<CreditRecord> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = COL_CREDIT_IS_PAID + " = 0 AND " + COL_CREDIT_DUE_MILLIS + " > 0"
                + (onlyFavorites ? " AND " + COL_CREDIT_IS_FAVORITE + " = 1" : "");
        Cursor cursor = db.query(TABLE_CREDITS, null, selection,
                null, null, null, COL_CREDIT_DUE_MILLIS + " ASC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(parseCreditFromCursor(cursor));
            }
            cursor.close();
        }
        return list;
    }

    public int getPendingRemindersCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        long now = System.currentTimeMillis();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_CREDITS
                + " WHERE " + COL_CREDIT_IS_PAID + " = 0 AND " + COL_CREDIT_DUE_MILLIS + " > 0 AND "
                + COL_CREDIT_DUE_MILLIS + " <= ?", new String[]{String.valueOf(now + 86400000L)});
        int count = 0;
        if (cursor != null) {
            if (cursor.moveToFirst()) count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    public double getTotalAmountByType(String type) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT SUM(" + COL_CREDIT_AMOUNT + ") FROM " + TABLE_CREDITS
                + " WHERE " + COL_CREDIT_TYPE + " = ? AND " + COL_CREDIT_IS_PAID + " = 0", new String[]{type});
        double sum = 0;
        if (cursor != null) {
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                sum = cursor.getDouble(0);
            }
            cursor.close();
        }
        return sum;
    }

    public double getTotalAmountByType(String type, String currency) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT SUM(" + COL_CREDIT_AMOUNT + ") FROM " + TABLE_CREDITS
                + " WHERE " + COL_CREDIT_TYPE + " = ? AND " + COL_CREDIT_IS_PAID + " = 0 AND ("
                + COL_CREDIT_CURRENCY + " = ? OR (? = 'درهم' AND (" + COL_CREDIT_CURRENCY + " IS NULL OR "
                + COL_CREDIT_CURRENCY + " = 'د.م')))", new String[]{type, currency, currency});
        double sum = 0;
        if (cursor != null) {
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                sum = cursor.getDouble(0);
            }
            cursor.close();
        }
        return sum;
    }

    private CreditRecord parseCreditFromCursor(Cursor cursor) {
        CreditRecord record = new CreditRecord();
        record.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREDIT_ID)));
        record.setType(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_TYPE)));
        record.setTitle(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_TITLE)));
        record.setPersonName(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_PERSON)));
        record.setAmount(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_CREDIT_AMOUNT)));
        record.setCurrency(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_CURRENCY)));
        record.setCreditDate(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_DATE)));
        record.setDueDate(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_DUE_DATE)));
        record.setDueDateMillis(cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREDIT_DUE_MILLIS)));
        record.setInvoiceImagePath(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_IMAGE_PATH)));
        record.setPaid(cursor.getInt(cursor.getColumnIndexOrThrow(COL_CREDIT_IS_PAID)) == 1);
        record.setNotes(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_NOTES)));
        int favIdx = cursor.getColumnIndex(COL_CREDIT_IS_FAVORITE);
        if (favIdx != -1 && !cursor.isNull(favIdx)) {
            record.setFavorite(cursor.getInt(favIdx) == 1);
        }
        record.setCreatedAt(cursor.getString(cursor.getColumnIndexOrThrow(COL_CREDIT_CREATED_AT)));
        return record;
    }

    // ==========================================
    // DEDICATED INVOICE OPERATIONS (PURCHASE RECEIPTS)
    // ==========================================

    public long insertInvoice(Invoice invoice) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_INV_SUPPLIER, invoice.getSupplierName());
        cv.put(COL_INV_TITLE, invoice.getTitle());
        cv.put(COL_INV_AMOUNT, invoice.getAmount());
        cv.put(COL_INV_CURRENCY, invoice.getCurrency());
        cv.put(COL_INV_DATE, invoice.getInvoiceDate());
        cv.put(COL_INV_DATE_MILLIS, invoice.getInvoiceDateMillis());
        cv.put(COL_INV_IMAGE_PATH, invoice.getImagePath());
        cv.put(COL_INV_NOTES, invoice.getNotes());
        cv.put(COL_INV_CATEGORY_NAME, invoice.getCategoryName());
        cv.put(COL_INV_IS_FAVORITE, invoice.isFavorite() ? 1 : 0);

        long id = db.insert(TABLE_INVOICES, null, cv);
        if (id != -1) {
            logChange("INSERT_INVOICE", TABLE_INVOICES, id, "إضافة فاتورة شراء: " + invoice.getSupplierName());
        }
        return id;
    }

    public boolean updateInvoice(Invoice invoice) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_INV_SUPPLIER, invoice.getSupplierName());
        cv.put(COL_INV_TITLE, invoice.getTitle());
        cv.put(COL_INV_AMOUNT, invoice.getAmount());
        cv.put(COL_INV_CURRENCY, invoice.getCurrency());
        cv.put(COL_INV_DATE, invoice.getInvoiceDate());
        cv.put(COL_INV_DATE_MILLIS, invoice.getInvoiceDateMillis());
        cv.put(COL_INV_IMAGE_PATH, invoice.getImagePath());
        cv.put(COL_INV_NOTES, invoice.getNotes());
        cv.put(COL_INV_CATEGORY_NAME, invoice.getCategoryName());
        cv.put(COL_INV_IS_FAVORITE, invoice.isFavorite() ? 1 : 0);

        int rows = db.update(TABLE_INVOICES, cv, COL_INV_ID + " = ?", new String[]{String.valueOf(invoice.getId())});
        if (rows > 0) {
            logChange("UPDATE_INVOICE", TABLE_INVOICES, invoice.getId(), "تعديل فاتورة شراء: " + invoice.getSupplierName());
        }
        return rows > 0;
    }

    public boolean deleteInvoice(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        int rows = db.delete(TABLE_INVOICES, COL_INV_ID + " = ?", new String[]{String.valueOf(id)});
        if (rows > 0) {
            logChange("DELETE_INVOICE", TABLE_INVOICES, id, "حذف فاتورة شراء ID: " + id);
        }
        return rows > 0;
    }

    public Invoice getInvoiceById(long id) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_INVOICES, null, COL_INV_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null);
        Invoice invoice = null;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                invoice = parseInvoiceFromCursor(cursor);
            }
            cursor.close();
        }
        return invoice;
    }

    public List<Invoice> getAllInvoices() {
        return getAllInvoices(false);
    }

    public List<Invoice> getAllInvoices(boolean onlyFavorites) {
        List<Invoice> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = onlyFavorites ? COL_INV_IS_FAVORITE + " = 1" : null;
        Cursor cursor = db.query(TABLE_INVOICES, null, selection, null, null, null,
                COL_INV_DATE_MILLIS + " DESC, " + COL_INV_ID + " DESC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(parseInvoiceFromCursor(cursor));
            }
            cursor.close();
        }
        return list;
    }

    public boolean setInvoiceFavorite(long id, boolean isFavorite) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_INV_IS_FAVORITE, isFavorite ? 1 : 0);
        return db.update(TABLE_INVOICES, cv, COL_INV_ID + " = ?", new String[]{String.valueOf(id)}) > 0;
    }

    private Invoice parseInvoiceFromCursor(Cursor cursor) {
        Invoice invoice = new Invoice();
        invoice.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COL_INV_ID)));
        invoice.setSupplierName(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_SUPPLIER)));
        invoice.setTitle(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_TITLE)));
        invoice.setAmount(cursor.getDouble(cursor.getColumnIndexOrThrow(COL_INV_AMOUNT)));
        invoice.setCurrency(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_CURRENCY)));
        invoice.setInvoiceDate(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_DATE)));
        invoice.setInvoiceDateMillis(cursor.getLong(cursor.getColumnIndexOrThrow(COL_INV_DATE_MILLIS)));
        invoice.setImagePath(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_IMAGE_PATH)));
        invoice.setNotes(cursor.getString(cursor.getColumnIndexOrThrow(COL_INV_NOTES)));
        int catNameIdx = cursor.getColumnIndex(COL_INV_CATEGORY_NAME);
        if (catNameIdx != -1 && !cursor.isNull(catNameIdx)) {
            invoice.setCategoryName(cursor.getString(catNameIdx));
        }
        int favIdx = cursor.getColumnIndex(COL_INV_IS_FAVORITE);
        if (favIdx != -1 && !cursor.isNull(favIdx)) {
            invoice.setFavorite(cursor.getInt(favIdx) == 1);
        }
        int createdIdx = cursor.getColumnIndex(COL_INV_CREATED_AT);
        if (createdIdx != -1 && !cursor.isNull(createdIdx)) {
            invoice.setCreatedAt(cursor.getLong(createdIdx));
        }
        return invoice;
    }

    // ==========================================
    // DEDICATED INVOICE CATEGORIES OPERATIONS
    // ==========================================

    /**
     * Inserts an invoice-only category into TABLE_INVOICE_CATEGORIES.
     * Does NOT touch product categories.
     */
    public long insertInvoiceCategory(String name) {
        if (name == null || name.trim().isEmpty()) {
            return -1;
        }
        name = name.trim();
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_INV_CAT_NAME, name);
        long id = db.insertWithOnConflict(TABLE_INVOICE_CATEGORIES, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        if (id != -1) {
            logChange("INSERT_INVOICE_CATEGORY", TABLE_INVOICE_CATEGORIES, id, "إضافة قسم فواتير: " + name);
        }
        return id;
    }

    /**
     * Retrieves all invoice-only categories.
     * Invoice-only categories NEVER appear in the product category list.
     */
    public List<String> getAllInvoiceOnlyCategories() {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_INVOICE_CATEGORIES, new String[]{COL_INV_CAT_NAME},
                null, null, null, null, COL_INV_CAT_NAME + " ASC");
        if (cursor != null) {
            while (cursor.moveToNext()) {
                list.add(cursor.getString(0));
            }
            cursor.close();
        }
        return list;
    }

    /**
     * Retrieves all categories available for Invoices:
     * Product categories are automatically included alongside invoice-only categories.
     */
    public List<String> getAllCategoriesForInvoices() {
        List<String> combined = new ArrayList<>();
        // 1. Product categories
        List<Category> productCats = getAllCategories();
        if (productCats != null) {
            for (Category c : productCats) {
                if (c.getName() != null && !c.getName().trim().isEmpty()) {
                    String trimmed = c.getName().trim();
                    if (!combined.contains(trimmed)) {
                        combined.add(trimmed);
                    }
                }
            }
        }
        // 2. Invoice-only categories
        List<String> invoiceOnlyCats = getAllInvoiceOnlyCategories();
        if (invoiceOnlyCats != null) {
            for (String name : invoiceOnlyCats) {
                if (name != null && !name.trim().isEmpty()) {
                    String trimmed = name.trim();
                    if (!combined.contains(trimmed)) {
                        combined.add(trimmed);
                    }
                }
            }
        }
        return combined;
    }
}

