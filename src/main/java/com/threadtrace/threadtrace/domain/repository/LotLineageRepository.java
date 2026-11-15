package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.LotLineage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface LotLineageRepository extends JpaRepository<LotLineage, UUID> {

    List<LotLineage> findByParentLotId(UUID parentLotId);

    List<LotLineage> findByChildLotId(UUID childLotId);

    @Query(value = """
            WITH RECURSIVE backward_tree AS (
                SELECT
                    1 AS depth,
                    ll.parent_lot_id,
                    p_lot.lot_code AS parent_lot_code,
                    ll.child_lot_id,
                    c_lot.lot_code AS child_lot_code,
                    ll.process_step,
                    ll.allocated_quantity,
                    p_lot.material_description,
                    p_lot.brand_code,
                    p_lot.organic_percentage,
                    p_lot.recycled_percentage,
                    f.name AS facility_name,
                    pt.name AS party_name,
                    ARRAY[ll.child_lot_id, ll.parent_lot_id] AS visited_path
                FROM lot_lineage ll
                JOIN lots p_lot ON ll.parent_lot_id = p_lot.id
                JOIN lots c_lot ON ll.child_lot_id = c_lot.id
                LEFT JOIN facilities f ON p_lot.current_facility_id = f.id
                LEFT JOIN parties pt ON f.party_id = pt.id
                WHERE ll.child_lot_id = :targetLotId

                UNION ALL

                SELECT
                    bt.depth + 1,
                    ll.parent_lot_id,
                    p_lot.lot_code AS parent_lot_code,
                    ll.child_lot_id,
                    c_lot.lot_code AS child_lot_code,
                    ll.process_step,
                    ll.allocated_quantity,
                    p_lot.material_description,
                    p_lot.brand_code,
                    p_lot.organic_percentage,
                    p_lot.recycled_percentage,
                    f.name AS facility_name,
                    pt.name AS party_name,
                    bt.visited_path || ll.parent_lot_id
                FROM lot_lineage ll
                JOIN backward_tree bt ON ll.child_lot_id = bt.parent_lot_id
                JOIN lots p_lot ON ll.parent_lot_id = p_lot.id
                JOIN lots c_lot ON ll.child_lot_id = c_lot.id
                LEFT JOIN facilities f ON p_lot.current_facility_id = f.id
                LEFT JOIN parties pt ON f.party_id = pt.id
                WHERE NOT (ll.parent_lot_id = ANY(bt.visited_path))
                  AND bt.depth < 20
            )
            SELECT
                depth,
                parent_lot_id,
                parent_lot_code,
                child_lot_id,
                child_lot_code,
                process_step,
                allocated_quantity,
                material_description,
                brand_code,
                organic_percentage,
                recycled_percentage,
                facility_name,
                party_name
            FROM backward_tree
            ORDER BY depth ASC
            """, nativeQuery = true)
    List<TraceNodeProjection> findBackwardTrace(@Param("targetLotId") UUID targetLotId);

    @Query(value = """
            WITH RECURSIVE forward_tree AS (
                SELECT
                    1 AS depth,
                    ll.parent_lot_id,
                    p_lot.lot_code AS parent_lot_code,
                    ll.child_lot_id,
                    c_lot.lot_code AS child_lot_code,
                    ll.process_step,
                    ll.allocated_quantity,
                    c_lot.material_description,
                    c_lot.brand_code,
                    c_lot.organic_percentage,
                    c_lot.recycled_percentage,
                    f.name AS facility_name,
                    pt.name AS party_name,
                    ARRAY[ll.parent_lot_id, ll.child_lot_id] AS visited_path
                FROM lot_lineage ll
                JOIN lots p_lot ON ll.parent_lot_id = p_lot.id
                JOIN lots c_lot ON ll.child_lot_id = c_lot.id
                LEFT JOIN facilities f ON c_lot.current_facility_id = f.id
                LEFT JOIN parties pt ON f.party_id = pt.id
                WHERE ll.parent_lot_id = :sourceLotId

                UNION ALL

                SELECT
                    ft.depth + 1,
                    ll.parent_lot_id,
                    p_lot.lot_code AS parent_lot_code,
                    ll.child_lot_id,
                    c_lot.lot_code AS child_lot_code,
                    ll.process_step,
                    ll.allocated_quantity,
                    c_lot.material_description,
                    c_lot.brand_code,
                    c_lot.organic_percentage,
                    c_lot.recycled_percentage,
                    f.name AS facility_name,
                    pt.name AS party_name,
                    ft.visited_path || ll.child_lot_id
                FROM lot_lineage ll
                JOIN forward_tree ft ON ll.parent_lot_id = ft.child_lot_id
                JOIN lots p_lot ON ll.parent_lot_id = p_lot.id
                JOIN lots c_lot ON ll.child_lot_id = c_lot.id
                LEFT JOIN facilities f ON c_lot.current_facility_id = f.id
                LEFT JOIN parties pt ON f.party_id = pt.id
                WHERE NOT (ll.child_lot_id = ANY(ft.visited_path))
                  AND ft.depth < 20
            )
            SELECT
                depth,
                parent_lot_id,
                parent_lot_code,
                child_lot_id,
                child_lot_code,
                process_step,
                allocated_quantity,
                material_description,
                brand_code,
                organic_percentage,
                recycled_percentage,
                facility_name,
                party_name
            FROM forward_tree
            ORDER BY depth ASC
            """, nativeQuery = true)
    List<TraceNodeProjection> findForwardTrace(@Param("sourceLotId") UUID sourceLotId);
}